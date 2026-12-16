package com.zc.mybackcrud.shardtask;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zc.mybackcrud.mapper.ShardMapper;
import com.zc.mybackcrud.mapper.ShardTagFailItemMapper;
import com.zc.mybackcrud.mapper.ShardTagShardMapper;
import com.zc.mybackcrud.pojo.Emp;
import com.zc.mybackcrud.pojo.PageResult;
import com.zc.mybackcrud.pojo.Result;
import com.zc.mybackcrud.pojo.Shard.CreateShardTaskDTO;
import com.zc.mybackcrud.pojo.Shard.ShardAggregateVO;
import com.zc.mybackcrud.pojo.Shard.ShardTagFailItem;
import com.zc.mybackcrud.pojo.Shard.ShardTagShard;
import com.zc.mybackcrud.pojo.Shard.ShardTagTask;
import com.zc.mybackcrud.pojo.Shard.SplitProgressVO;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.producer.DefaultMQProducer;
import org.apache.rocketmq.common.message.Message;
import org.apache.shiro.SecurityUtils;
import org.apache.shiro.subject.Subject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 千万级文件切片打标服务实现（极简 MVP 版）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ShardTaskServiceImpl implements ShardTaskService {

    private final ShardMapper shardTagTaskMapper;
    private final ShardTagShardMapper shardTagShardMapper;
    private final ShardTagFailItemMapper shardTagFailItemMapper;
    private final FileShardSplitter fileShardSplitter;
    private final DefaultMQProducer producer;

    @Value("${shard-mq.topic:shard-tag-topic}")
    private String shardTopic;

    /**
     * 独立的拆片异步线程池（2 线程专责流式扫描大文件，不阻塞 HTTP 接口）
     */
    private final ExecutorService splitExecutor = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "shard-file-splitter");
        t.setDaemon(true);
        return t;
    });

    /**
     * 暂存 SPLITTING 阶段的按字节实时扫描进度（taskId -> SplitProgressVO），拆片完即清理
     */
    private final ConcurrentHashMap<Long, SplitProgressVO> splitProgressMap = new ConcurrentHashMap<>();

    @PreDestroy
    public void shutdown() {
        splitExecutor.shutdown();
    }

    @Override
    public Result createShardTask(CreateShardTaskDTO dto) {
        Integer userId = getCurrentUserId();
        if (userId == null) {
            return Result.error("未获取到当前登录用户");
        }
        if (dto == null || StrUtil.isBlank(dto.getTaskName()) || StrUtil.isBlank(dto.getFilePath())) {
            return Result.error("任务名称和文件路径不能为空");
        }

        // 1. 校验本机大文件是否存在，并 O(1) 获取总字节数
        Path path = Path.of(dto.getFilePath().trim());
        if (!Files.exists(path) || Files.isDirectory(path)) {
            return Result.error("文件不存在，请先生成测试文件: " + dto.getFilePath());
        }

        long fileSizeBytes;
        try {
            fileSizeBytes = Files.size(path);
        } catch (Exception e) {
            return Result.error("读取文件大小失败: " + e.getMessage());
        }

        int shardSize = (dto.getShardSize() != null && dto.getShardSize() >= 500) ? dto.getShardSize() : 5000;
        String mode = StrUtil.isNotBlank(dto.getMode()) ? dto.getMode() : "MANUAL_BATCH";
        String manualTagsJson = (dto.getManualTags() != null && !dto.getManualTags().isEmpty())
                ? JSONUtil.toJsonStr(dto.getManualTags())
                : null;

        // 2. 插入主任务表（初始状态 SPLITTING，毫秒级落库）
        ShardTagTask task = ShardTagTask.builder()
                .taskName(dto.getTaskName().trim())
                .mode(mode)
                .manualTags(manualTagsJson)
                .filePath(path.toString())
                .shardSize((long) shardSize)
                .totalCount(0L)
                .doneCount(0L)
                .failCount(0L)
                .totalShards(0L)
                .doneShards(0L)
                .status("SPLITTING")
                .creatorId(Long.valueOf(userId))
                .build();
        shardTagTaskMapper.insert(task);
        Long taskId = task.getId();

        // 初始化 0% 字节进度，前端提交后立刻点「查进度」即可看到
        splitProgressMap.put(taskId, new SplitProgressVO(0, 0L, fileSizeBytes, 0L, 0L));

        // 3. 异步流式切分大文件 -> 批量插分片表 -> 更新主表 RUNNING -> 投递分片 MQ
        // 断点建议点 2：这里提交到后台线程池后，HTTP 接口会立刻返回 taskId
        splitExecutor.submit(() -> asyncSplitAndDispatch(task, shardSize));

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("taskId", taskId);
        data.put("status", "SPLITTING");
        return Result.success(data);
    }

    /**
     * 后台异步执行：流式切分大文件 -> 批量落库 shard_tag_shard -> 发 MQ
     */
    private void asyncSplitAndDispatch(ShardTagTask task, int shardSize) {
        Long taskId = task.getId();
        long startMs = System.currentTimeMillis();
        List<ShardTagShard> allCreatedShards = new ArrayList<>();

        try {
            log.info("[切片任务 #{}] 开始流式扫描切分文件: {}, shardSize={}", taskId, task.getFilePath(), shardSize);

            // 1. 流式扫文件，每满 50 片批量写入 shard_tag_shard 并更新字节进度
            FileShardSplitter.SplitResult splitResult = fileShardSplitter.splitAndBatchSave(
                    taskId,
                    task.getFilePath(),
                    shardSize,
                    batch -> {
                        shardTagShardMapper.batchInsert(batch); // 执行后 batch 内每条 shard.getId() 已自动回填
                        allCreatedShards.addAll(batch);
                    },
                    progress -> splitProgressMap.put(taskId, progress)
            );

            // 2. 切分并全部落库完成：先把主表真实 total_count / total_shards / status 确定下来，再发 MQ
            // （关键：先确定总分片数再发消息，避免第 1 片消费太快误判整个任务已全部收口！）
            if (splitResult.getTotalShards() == 0) {
                shardTagTaskMapper.update(
                        new UpdateWrapper<ShardTagTask>()
                                .set("status", "DONE")
                                .set("total_count", 0)
                                .set("total_shards", 0)
                                .eq("id", taskId)
                );
                return;
            }

            shardTagTaskMapper.update(
                    new UpdateWrapper<ShardTagTask>()
                            .set("total_count", splitResult.getTotalRows())
                            .set("total_shards", splitResult.getTotalShards())
                            .set("status", "RUNNING")
                            .eq("id", taskId)
            );
            // 切到 RUNNING 后清理内存里的切分进度
            splitProgressMap.remove(taskId);

            long splitCost = System.currentTimeMillis() - startMs;
            log.info("[切片任务 #{}] 流式切分落库完成：共 {} 行 / {} 片，耗时 {} ms，开始投递分片 MQ...",
                    taskId, splitResult.getTotalRows(), splitResult.getTotalShards(), splitCost);

            // 3. 循环投递分片消息（1000 万行也只发 2000 条轻量消息！）
            // 断点建议点 3：观察每条消息只传 4 个元数据字段，不传具体 CSV 行
            for (ShardTagShard shard : allCreatedShards) {
                Map<String, Object> body = new LinkedHashMap<>();
                body.put("taskId", taskId);
                body.put("shardId", shard.getId());
                body.put("shardNo", shard.getShardNo());
                body.put("mode", task.getMode());

                String keys = taskId + ":shard:" + shard.getShardNo();
                Message msg = new Message(
                        shardTopic,
                        task.getMode(),
                        keys,
                        JSONUtil.toJsonStr(body).getBytes(StandardCharsets.UTF_8)
                );
                producer.send(msg);
            }

            log.info("[切片任务 #{}] 全部 {} 条分片消息投递完成，总准备耗时 {} ms",
                    taskId, allCreatedShards.size(), System.currentTimeMillis() - startMs);

        } catch (Exception e) {
            log.error("[切片任务 #{}] 拆片或投递 MQ 失败", taskId, e);
            shardTagTaskMapper.update(
                    new UpdateWrapper<ShardTagTask>()
                            .set("status", "FAILED")
                            .set("err_msg", StrUtil.maxLength(e.getMessage(), 250))
                            .eq("id", taskId)
            );
        } finally {
            splitProgressMap.remove(taskId);
        }
    }

    @Override
    public PageResult listTasks(int page, int pageSize, String mode, String status) {
        Integer userId = getCurrentUserId();
        if (userId == null) {
            return new PageResult(0, List.of());
        }
        QueryWrapper<ShardTagTask> wrapper = new QueryWrapper<ShardTagTask>()
                .eq("creator_id", userId)
                .eq(StrUtil.isNotBlank(mode), "mode", mode)
                .eq(StrUtil.isNotBlank(status), "status", status)
                .orderByDesc("id");

        Page<ShardTagTask> paged = shardTagTaskMapper.selectPage(new Page<>(page, pageSize), wrapper);
        // 对当前页处于 RUNNING 的任务实时合并一次分片聚合计数，刷新列表也能直接看到进度
        for (ShardTagTask row : paged.getRecords()) {
            if ("RUNNING".equals(row.getStatus())) {
                ShardAggregateVO agg = shardTagShardMapper.aggregateByTaskId(row.getId());
                if (agg != null) {
                    row.setDoneCount(agg.getTotalDone());
                    row.setFailCount(agg.getTotalFail());
                    row.setDoneShards(agg.getDoneShards());
                }
            }
        }
        return new PageResult(paged.getTotal(), paged.getRecords());
    }

    @Override
    public Result getTaskProgress(Long taskId) {
        ShardTagTask task = shardTagTaskMapper.selectById(taskId);
        if (task == null) {
            return Result.error("切片任务不存在: " + taskId);
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("taskId", taskId);
        data.put("status", task.getStatus());

        // 阶段 1：正在流式扫描大文件落库分片 -> 返回按字节算出的实时百分比
        if ("SPLITTING".equals(task.getStatus())) {
            SplitProgressVO sp = splitProgressMap.get(taskId);
            data.put("splitPercent", sp != null ? sp.getSplitPercent() : 0);
            data.put("scannedBytes", sp != null ? sp.getScannedBytes() : 0L);
            data.put("fileSizeBytes", sp != null ? sp.getFileSizeBytes() : 0L);
            data.put("scannedRows", sp != null ? sp.getScannedRows() : 0L);
            data.put("createdShards", sp != null ? sp.getCreatedShards() : 0L);
            data.put("total", 0L);
            data.put("done", 0L);
            data.put("fail", 0L);
            data.put("totalShards", 0L);
            data.put("doneShards", 0L);
            data.put("failShards", 0L);
            return Result.success(data);
        }

        // 阶段 2：已进入分片消费或已到达终态 -> 走 1 条分片表聚合 SQL（1~2ms）
        ShardAggregateVO agg = shardTagShardMapper.aggregateByTaskId(taskId);
        data.put("splitPercent", 100);
        data.put("total", task.getTotalCount());
        data.put("done", agg != null ? agg.getTotalDone() : task.getDoneCount());
        data.put("fail", agg != null ? agg.getTotalFail() : task.getFailCount());
        data.put("totalShards", task.getTotalShards());
        data.put("doneShards", agg != null ? agg.getDoneShards() : task.getDoneShards());
        data.put("failShards", agg != null ? agg.getFailShards() : 0L);
        data.put("outputPath", task.getOutputPath());
        return Result.success(data);
    }

    @Override
    public PageResult listShards(Long taskId, int page, int pageSize, String status) {
        QueryWrapper<ShardTagShard> wrapper = new QueryWrapper<ShardTagShard>()
                .eq("task_id", taskId)
                .eq(StrUtil.isNotBlank(status), "status", status)
                .orderByAsc("shard_no");
        Page<ShardTagShard> paged = shardTagShardMapper.selectPage(new Page<>(page, pageSize), wrapper);
        return new PageResult(paged.getTotal(), paged.getRecords());
    }

    @Override
    public PageResult listFailItems(Long taskId, int page, int pageSize) {
        QueryWrapper<ShardTagFailItem> wrapper = new QueryWrapper<ShardTagFailItem>()
                .eq("task_id", taskId)
                .orderByDesc("id");
        Page<ShardTagFailItem> paged = shardTagFailItemMapper.selectPage(new Page<>(page, pageSize), wrapper);
        return new PageResult(paged.getTotal(), paged.getRecords());
    }

    private Integer getCurrentUserId() {
        Subject subject = SecurityUtils.getSubject();
        Emp emp = (Emp) subject.getPrincipal();
        return emp == null ? null : emp.getId();
    }
}
