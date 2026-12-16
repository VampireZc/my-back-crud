package com.zc.mybackcrud.shardtask;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.zc.mybackcrud.mapper.ShardMapper;
import com.zc.mybackcrud.mapper.ShardTagFailItemMapper;
import com.zc.mybackcrud.mapper.ShardTagShardMapper;
import com.zc.mybackcrud.pojo.Shard.ShardAggregateVO;
import com.zc.mybackcrud.pojo.Shard.ShardTagFailItem;
import com.zc.mybackcrud.pojo.Shard.ShardTagShard;
import com.zc.mybackcrud.pojo.Shard.ShardTagTask;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.consumer.DefaultMQPushConsumer;
import org.apache.rocketmq.client.consumer.listener.ConsumeConcurrentlyContext;
import org.apache.rocketmq.client.consumer.listener.ConsumeConcurrentlyStatus;
import org.apache.rocketmq.client.consumer.listener.MessageListenerConcurrently;
import org.apache.rocketmq.client.exception.MQClientException;
import org.apache.rocketmq.common.message.MessageExt;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;

/**
 * 千万级文件切片消费者（核心灵魂 ②）：
 * 1. 乐观锁抢占分片（PENDING/FAILED -> RUNNING），天然防重复消费；
 * 2. FileChannel 精确按 [startOffset, endOffset) 读取单片（5000 行仅 ~450KB），零 OOM、零中文乱码；
 * 3. 片内单行 try-catch 隔离：成功行流式直写独立分片结果文件，异常行攒批 INSERT IGNORE 落失败表；
 * 4. 整片结束 1 次覆盖写分片表 + 查聚合 SQL，所有分片终态后一次性收口主表（彻底消灭主表热点行锁）。
 */
@Slf4j
@Component
public class ShardTaskConsumer implements MessageListenerConcurrently {

    @Value("${rocketmq.name-server}")
    private String nameServer;

    @Value("${shard-mq.topic:shard-tag-topic}")
    private String topic;

    @Value("${shard-mq.consumer-group:shard-tag-consumer-group}")
    private String consumerGroup;

    @Value("${shard-mq.consume-thread-min:4}")
    private int consumeThreadMin;

    @Value("${shard-mq.consume-thread-max:8}")
    private int consumeThreadMax;

    @Value("${shard-mq.max-reconsume-times:3}")
    private int maxReconsumeTimes;

    @Value("${shard-mq.output-base-dir:/tmp/shard_tag_output}")
    private String outputBaseDir;

    @Autowired
    private ShardMapper shardTagTaskMapper;

    @Autowired
    private ShardTagShardMapper shardTagShardMapper;

    @Autowired
    private ShardTagFailItemMapper shardTagFailItemMapper;

    private DefaultMQPushConsumer consumer;

    @PostConstruct
    public void init() throws MQClientException {
        consumer = new DefaultMQPushConsumer(consumerGroup);
        consumer.setNamesrvAddr(nameServer);
        consumer.subscribe(topic, "*");
        consumer.setConsumeThreadMin(consumeThreadMin);
        consumer.setConsumeThreadMax(consumeThreadMax);
        consumer.setMaxReconsumeTimes(maxReconsumeTimes);
        consumer.registerMessageListener(this);
        consumer.start();
        log.info("ShardTaskConsumer 启动成功: topic={}, group={}, threads={}~{}",
                topic, consumerGroup, consumeThreadMin, consumeThreadMax);
    }

    @PreDestroy
    public void destroy() {
        if (consumer != null) {
            consumer.shutdown();
            log.info("ShardTaskConsumer 已关闭");
        }
    }

    @Override
    public ConsumeConcurrentlyStatus consumeMessage(List<MessageExt> msgs, ConsumeConcurrentlyContext context) {
        for (MessageExt msg : msgs) {
            String rawJson = new String(msg.getBody(), StandardCharsets.UTF_8);
            JSONObject json = JSONUtil.parseObj(rawJson);
            Long taskId = json.getLong("taskId");
            Long shardId = json.getLong("shardId");
            Long shardNo = json.getLong("shardNo");
            String mode = json.getStr("mode");

            Path taskOutputDir = Path.of(outputBaseDir, "task_" + taskId);

            try {
                // 断点建议点 4：① 乐观锁抢占分片，已 DONE 或 RUNNING 直接幂等跳过
                int claimed = shardTagShardMapper.update(
                        new UpdateWrapper<ShardTagShard>()
                                .set("status", "RUNNING")
                                .eq("id", shardId)
                                .in("status", "PENDING", "FAILED")
                );
                if (claimed == 0) {
                    log.debug("[分片跳过] taskId={}, shardId={} 已被处理", taskId, shardId);
                    return ConsumeConcurrentlyStatus.CONSUME_SUCCESS;
                }

                ShardTagShard shard = shardTagShardMapper.selectById(shardId);
                ShardTagTask task = shardTagTaskMapper.selectById(taskId);
                if (shard == null || task == null) {
                    return ConsumeConcurrentlyStatus.CONSUME_SUCCESS;
                }

                // AI 模式按整片模拟 Batch API 耗时（切勿单行 sleep，否则 1000 万行会跑几十天）
                if ("AI_AUTO".equals(mode)) {
                    Thread.sleep(150);
                }

                // 断点建议点 5：② FileChannel 精确定位字节区间 [startOffset, endOffset)，单片约 450KB
                String chunkText = readExactByteRangeUtf8(task.getFilePath(), shard.getStartOffset(), shard.getEndOffset());
                String[] lines = chunkText.split("\r?\n");

                // 提前准备好输出目录与本片专属结果文件（每片独立文件，多线程零锁冲突，重试覆盖写天然幂等）
                Files.createDirectories(taskOutputDir);
                Path shardOutFile = taskOutputDir.resolve(String.format("shard_%04d.jsonl", shardNo));
                String tagsJson = resolveTagsJson(mode, task.getManualTags());

                long doneInShard = 0;
                long failInShard = 0;
                List<ShardTagFailItem> failList = new ArrayList<>();
                StringBuilder outLine = new StringBuilder(256);

                // ③ 片内逐行处理：每行单独 try-catch，异常行进 failList 绝不中断整片
                try (BufferedWriter writer = Files.newBufferedWriter(
                        shardOutFile,
                        StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE,
                        StandardOpenOption.TRUNCATE_EXISTING
                )) {
                    long startLineNo = shard.getStartLineNo() != null ? shard.getStartLineNo() : 1L;
                    for (int idx = 0; idx < lines.length; idx++) {
                        String line = lines[idx];
                        if (line.isEmpty()) {
                            continue;
                        }
                        long currentLineNo = startLineNo + idx;
                        String materialId = "";
                        String rawContent = line;
                        try {
                            int commaIdx = line.indexOf(',');
                            if (commaIdx <= 0) {
                                throw new IllegalArgumentException("CSV 缺少逗号分隔符");
                            }
                            materialId = line.substring(0, commaIdx).trim();
                            rawContent = line.substring(commaIdx + 1);
                            if (materialId.isEmpty()) {
                                throw new IllegalArgumentException("material_id 为空");
                            }
                            // 命中 [ERROR] 模拟单行打标失败，走片内异常隔离
                            if (rawContent.contains("[ERROR]")) {
                                throw new RuntimeException("命中模拟异常标识 [ERROR]");
                            }

                            // 成功行：流式写入分片结果文件（不落千万行在线 MySQL 表）
                            outLine.setLength(0);
                            appendResultJsonLine(outLine, materialId, mode, tagsJson);
                            writer.write(outLine.toString());
                            doneInShard++;
                        } catch (Exception lineEx) {
                            // 单行失败绝不往外抛！记入本片失败集合，继续跑下一行
                            failInShard++;
                            failList.add(ShardTagFailItem.builder()
                                    .taskId(taskId)
                                    .shardId(shardId)
                                    .shardNo(shardNo)
                                    .lineNo(currentLineNo)
                                    .materialId(StrUtil.isBlank(materialId) ? "LINE-" + currentLineNo : StrUtil.maxLength(materialId, 60))
                                    .rawContent(StrUtil.maxLength(rawContent, 500))
                                    .errMsg(StrUtil.maxLength(lineEx.getMessage(), 250))
                                    .build());
                        }
                    }
                }

                // ④ 整片结束：批量幂等落失败行 + 1 次覆盖写更新分片表（绝不用 +=，重跑也不超 100%）
                if (!failList.isEmpty()) {
                    shardTagFailItemMapper.batchInsertIgnore(failList);
                }

                // 断点建议点 6：观察单次覆盖写分片表 + 聚合判断整批任务是否收口
                shardTagShardMapper.update(
                        new UpdateWrapper<ShardTagShard>()
                                .set("status", "DONE")
                                .set("done_count", doneInShard)
                                .set("fail_count", failInShard)
                                .set("err_msg", null)
                                .eq("id", shardId)
                );

                checkAndFinishTask(taskId, taskOutputDir.toString());

            } catch (Exception e) {
                // 仅当整片级系统故障（如文件被删、磁盘满、数据库连接断开）才会进外层 catch
                int reconsumeTimes = msg.getReconsumeTimes();
                String errMsg = StrUtil.maxLength(e.getMessage(), 250);
                if (reconsumeTimes < maxReconsumeTimes) {
                    int nextRetry = reconsumeTimes + 1;
                    log.warn("[分片系统异常] 准备第 {} 次重试: taskId={}, shardId={}, err={}",
                            nextRetry, taskId, shardId, errMsg);
                    shardTagShardMapper.update(
                            new UpdateWrapper<ShardTagShard>()
                                    .set("status", "PENDING")
                                    .set("retry_count", nextRetry)
                                    .set("err_msg", errMsg)
                                    .eq("id", shardId)
                    );
                    return ConsumeConcurrentlyStatus.RECONSUME_LATER;
                } else {
                    log.error("[分片重试耗尽] 标 FAILED 移入死信队列: taskId={}, shardId={}, err={}",
                            taskId, shardId, errMsg);
                    shardTagShardMapper.update(
                            new UpdateWrapper<ShardTagShard>()
                                    .set("status", "FAILED")
                                    .set("retry_count", reconsumeTimes)
                                    .set("err_msg", errMsg)
                                    .eq("id", shardId)
                    );
                    checkAndFinishTask(taskId, taskOutputDir.toString());
                    return ConsumeConcurrentlyStatus.RECONSUME_LATER;
                }
            }
        }
        return ConsumeConcurrentlyStatus.CONSUME_SUCCESS;
    }

    /**
     * 按分片终态收口主任务（2000 行走索引聚合仅 1~2ms，全程只在全部结束时写 1 次主表）
     */
    private void checkAndFinishTask(Long taskId, String outputDir) {
        ShardAggregateVO agg = shardTagShardMapper.aggregateByTaskId(taskId);
        if (agg == null || agg.getTotalShards() == null || agg.getTotalShards() == 0) {
            return;
        }
        if (agg.getDoneShards() >= agg.getTotalShards()) {
            String finalStatus = (agg.getFailShards() == 0 && agg.getTotalFail() == 0) ? "DONE" : "PARTIAL_FAIL";
            shardTagTaskMapper.update(
                    new UpdateWrapper<ShardTagTask>()
                            .set("status", finalStatus)
                            .set("done_count", agg.getTotalDone())
                            .set("fail_count", agg.getTotalFail())
                            .set("done_shards", agg.getDoneShards())
                            .set("output_path", outputDir)
                            .eq("id", taskId)
                            .in("status", "RUNNING", "SPLITTING")
            );
            log.info("[切片任务 #{} 已收口] status={}, doneShards={}/{}, doneRows={}, failRows={}, output={}",
                    taskId, finalStatus, agg.getDoneShards(), agg.getTotalShards(),
                    agg.getTotalDone(), agg.getTotalFail(), outputDir);
        }
    }

    /**
     * 使用 FileChannel 精确读取 [startOffset, endOffset) 字节区间并按 UTF-8 解码
     */
    private String readExactByteRangeUtf8(String filePath, long startOffset, long endOffset) throws IOException {
        int byteLen = (int) (endOffset - startOffset);
        if (byteLen <= 0) {
            return "";
        }
        try (FileChannel channel = FileChannel.open(Path.of(filePath), StandardOpenOption.READ)) {
            channel.position(startOffset);
            ByteBuffer buffer = ByteBuffer.allocate(byteLen);
            while (buffer.hasRemaining()) {
                if (channel.read(buffer) == -1) {
                    break;
                }
            }
            return new String(buffer.array(), 0, buffer.position(), StandardCharsets.UTF_8);
        }
    }

    private String resolveTagsJson(String mode, String manualTagsJson) {
        if ("AI_AUTO".equals(mode)) {
            return "[\"AI自动标注\",\"核心卖点\"]";
        }
        return StrUtil.isNotBlank(manualTagsJson) ? manualTagsJson : "[\"规则批量标注\"]";
    }

    /**
     * 轻量拼装单行 JSONL，避免千万次循环中反复创建 Map 造成高频 GC
     */
    private void appendResultJsonLine(StringBuilder sb, String materialId, String mode, String tagsJson) {
        sb.append("{\"materialId\":\"");
        appendEscaped(sb, materialId);
        sb.append("\",\"mode\":\"").append(mode);
        sb.append("\",\"tags\":").append(tagsJson).append("}\n");
    }

    private void appendEscaped(StringBuilder sb, String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"' || c == '\\') {
                sb.append('\\').append(c);
            } else {
                sb.append(c);
            }
        }
    }
}
