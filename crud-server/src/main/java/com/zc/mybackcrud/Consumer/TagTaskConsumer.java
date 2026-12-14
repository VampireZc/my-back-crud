package com.zc.mybackcrud.Consumer;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.zc.mybackcrud.mapper.TaskItemMapper;
import com.zc.mybackcrud.mapper.TaskMapper;
import com.zc.mybackcrud.pojo.LabelTask;
import com.zc.mybackcrud.pojo.LabelTaskItem;
import com.zc.mybackcrud.service.TaskService;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.consumer.DefaultMQPushConsumer;
import org.apache.rocketmq.client.consumer.listener.ConsumeConcurrentlyContext;
import org.apache.rocketmq.client.consumer.listener.ConsumeConcurrentlyStatus;
import org.apache.rocketmq.client.consumer.listener.MessageListenerConcurrently;
import org.apache.rocketmq.client.exception.MQClientException;
import org.apache.rocketmq.client.stat.ConsumerStatsManager;
import org.apache.rocketmq.common.message.MessageExt;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class TagTaskConsumer implements MessageListenerConcurrently {
    @Value("${rocketmq.name-server}")
    private String nameServer;

    @Value("${rocketmq.consumer.group}")
    private String consumerGroup;

    @Value("${rocketmq.consumer.topic}")
    private String topic;

    private DefaultMQPushConsumer consumer;
    @Autowired
    private TaskItemMapper taskItemMapper;
    @Autowired
    private TaskMapper taskMapper;
    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @PostConstruct
    public void init() throws MQClientException {
        consumer = new DefaultMQPushConsumer(consumerGroup);
        consumer.setNamesrvAddr(nameServer);
        consumer.subscribe("tag-task-topic", "MANUAL_BATCH || AI_AUTO"); // 订阅主题和标签
        consumer.setConsumeThreadMin(4); // 设置消费者最小线程数
        consumer.setConsumeThreadMax(8); // 设置消费者最大线程数
        consumer.setMaxReconsumeTimes(3); // 设置最大重试次数
        consumer.registerMessageListener(this); // 注册消息监听器
        consumer.start();
    }


    @PreDestroy
    public void destroy() {
        if (consumer != null) {
            consumer.shutdown();
            log.info("TagTaskConsumer shutdown");
        }
    }


    @Override
    public ConsumeConcurrentlyStatus consumeMessage(List<MessageExt> msgs, ConsumeConcurrentlyContext context) {
        for (MessageExt msg : msgs){
            String str = new String(msg.getBody(), StandardCharsets.UTF_8);
            log.info("消息内容: {}", str);
            Map<String, Object> map = JSONUtil.parseObj(str);
            String key = "task:progress:" + map.get("taskId");

            try {
                int update = taskItemMapper.update(
                        new UpdateWrapper<LabelTaskItem>()
                                .set("status", "RUNNING")
                                .eq("id", map.get("itemId"))
                                .in("status", "FAILED","PENDING")
                );

                if (update == 0){ // 没有更新
                    return ConsumeConcurrentlyStatus.CONSUME_SUCCESS;
                }

                if (map.get("mode").equals("AI_AUTO")){ // AI自动模式
                    // 模拟AI自动模式
                    Thread.sleep(1000); // 模拟AI自动模式，等待1秒
                    // 随机失败
                    if (Math.random() > 0.5){
                        throw new RuntimeException("AI自动标注失败");
                    }else {
                        taskItemMapper.update(
                                new UpdateWrapper<LabelTaskItem>()
                                        .set("status", "DONE")
                                        .set("tag_result", "AI自动标注")
                                        .eq("id", map.get("itemId"))
                        );
                        stringRedisTemplate.opsForHash().increment(key, "done", 1);
                        // 更新任务表
                        taskMapper.update(
                                new UpdateWrapper<LabelTask>()
                                        .setSql("done_count = done_count + 1")
                                        .eq("id", map.get("taskId"))
                        );
                    }

                }else if (map.get("mode").equals("MANUAL_BATCH")){ // 手动批量模式
                    // 模拟手动批量模式
                    Thread.sleep(100); // 模拟手动批量模式，等待1秒
                    taskItemMapper.update(
                            new UpdateWrapper<LabelTaskItem>()
                                    .set("status", "DONE")
                                    .set("tag_result", map.get("manualTags"))
                                    .eq("id", map.get("itemId"))
                    );
                    stringRedisTemplate.opsForHash().increment(key, "done", 1);
                    // 更新任务表
                    taskMapper.update(
                            new UpdateWrapper<LabelTask>()
                                    .setSql("done_count = done_count + 1")
                                    .eq("id", map.get("taskId"))
                    );
                }


                checkAndFinishTask(String.valueOf(map.get("taskId")), key);


            } catch (Exception e){
                log.error("消费失败: {}", e.getMessage());
                int reconsumeTimes = msg.getReconsumeTimes();
                if (msg.getReconsumeTimes() < 3){
                    log.error("消息消费失败，重试次小于3次: {}", msg.getMsgId());
                    taskItemMapper.update(
                            new UpdateWrapper<LabelTaskItem>()
                                    .set("status", "PENDING")
                                    .set("retry_count", reconsumeTimes)
                                    .set("err_msg", e.getMessage())
                                    .eq("id", map.get("itemId"))
                    );
                    return ConsumeConcurrentlyStatus.RECONSUME_LATER; // 消费失败，需要重新消费
                }else if (msg.getReconsumeTimes() >= 3){
                    taskItemMapper.update(
                            new UpdateWrapper<LabelTaskItem>()
                                    .set("status", "FAILED")
                                    .set("retry_count", reconsumeTimes)
                                    .set("err_msg", e.getMessage())
                                    .eq("id", map.get("itemId"))
                    );
                    // 更新redis
                    stringRedisTemplate.opsForHash().increment(key, "fail", 1);
                    taskMapper.update(
                            new UpdateWrapper<LabelTask>()
                                    .setSql("fail_count = fail_count + 1")
                                    .eq("id", map.get("taskId"))
                    );
                    checkAndFinishTask(String.valueOf(map.get("taskId")), key);
                    return ConsumeConcurrentlyStatus.RECONSUME_LATER; // 移入死信队列
                }
            }
        }
        return ConsumeConcurrentlyStatus.CONSUME_SUCCESS; // 消费成功，手动确认消息
    }

    private void checkAndFinishTask(String taskId, String key) {
        // 当`done + fail == total` 时，更新任务状态为DONE
        int done = Integer.parseInt((String) stringRedisTemplate.opsForHash().get(key, "done"));
        int fail = Integer.parseInt((String) stringRedisTemplate.opsForHash().get(key, "fail"));
        int total = Integer.parseInt((String) stringRedisTemplate.opsForHash().get(key, "total"));
        log.info("当前进度,{}，{}，{}", done, fail, total);
        if (done + fail == total){ //全部打标完成
            taskMapper.update(
                    new UpdateWrapper<LabelTask>()
                            .set("status", "DONE")
                            .set("total_count", total)
                            .set("fail_count", fail)
                            .eq("id", taskId)
            );
        }
    }
}