package com.zc.mybackcrud.service.Impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.zc.mybackcrud.mapper.TaskItemMapper;
import com.zc.mybackcrud.mapper.TaskMapper;
import com.zc.mybackcrud.pojo.*;
import com.zc.mybackcrud.pojo.DTO.BatchDTO;
import com.zc.mybackcrud.pojo.DTO.ItemDTO;
import com.zc.mybackcrud.pojo.VO.TaskItemVo;
import com.zc.mybackcrud.service.TaskService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.producer.DefaultMQProducer;
import org.apache.rocketmq.common.message.Message;
import org.apache.shiro.SecurityUtils;
import org.apache.shiro.subject.Subject;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.io.Serializable;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import static cn.hutool.core.collection.ListUtil.partition;

@Service
@RequiredArgsConstructor
@Slf4j
public class TaskServiceImpl extends ServiceImpl<TaskMapper, LabelTask> implements TaskService {
    private final TaskItemMapper taskItemMapper;
    private final StringRedisTemplate stringRedisTemplate;
    private final DefaultMQProducer producer;
    @Qualifier("InsertItemPoolExecutor")
    private final ThreadPoolExecutor executor;
    @Override
    public PageResult getTaskList(int page, int pageSize, String mode, String status) {
        Integer userId = getCurrentUser();
        if (userId == null){
            return new PageResult(0, List.of());
        }
        Page<LabelTask> paged = query()
                .eq(mode != null,"mode", mode)
                .eq(status != null,"status", status)
                .eq("creator_id", userId)
                .page(new Page<>(page, pageSize));
        log.info("Task page: {}", paged.getRecords());
        return new PageResult(paged.getTotal(), paged.getRecords());
    }

    @Override
    public PageResult getTaskItems(Long id, int page, int pageSize) {
        QueryWrapper<LabelTaskItem> wrapper = new QueryWrapper<LabelTaskItem>()
                .eq("task_id", id);
        Page<LabelTaskItem> paged = taskItemMapper.selectPage(new Page<>(page, pageSize), wrapper);
        log.info("Task items page: {}", paged);
        List<LabelTaskItem> records = paged.getRecords();
        // 转换为 TaskItemVo
        List<TaskItemVo> itemVos = records.stream()
                .map(labelTaskItem -> BeanUtil.copyProperties(labelTaskItem, TaskItemVo.class)).toList();
        return new PageResult(paged.getTotal(), itemVos);
    }

    @Override
    public Result addTask(BatchDTO batchDTO) {
        Integer userId = getCurrentUser();
        if (batchDTO == null || userId == null) {
            return Result.error("校验失败");
        }

        LabelTask task = LabelTask.builder()
                .taskName(batchDTO.getTaskName())
                .mode(batchDTO.getMode())
                .totalCount(batchDTO.getItems().size())
                .creatorId(userId)
                .build();

        save(task);
        // 设置任务进度
        Map<String, String> map = Map.of(
                "total", String.valueOf(batchDTO.getItems().size()),
                "done", "0",
                "status", "RUNNING",
                "fail", "0"
        );
        String key = "task:progress:" + task.getId();
        stringRedisTemplate.opsForHash().putAll(key,map);
        stringRedisTemplate.expire(key, 20, TimeUnit.MINUTES);
        log.info("新增任务: {}", task);
        List<ItemDTO> items = batchDTO.getItems();

        int batchSize = 500;
        List<List<ItemDTO>> partition = partition(items, batchSize);
        List<CompletableFuture<List<LabelTaskItem>>> futures = partition.stream().map(list -> CompletableFuture.supplyAsync(() -> {
            List<LabelTaskItem> rows = list.stream().map(item -> {
                LabelTaskItem taskItem = LabelTaskItem.builder()
                        .taskId(task.getId())
                        .materialId(item.getMaterialId())
                        .rawContent(item.getRawContent())
                        .build();
//                if (batchDTO.getMode().equals("MANUAL_BATCH")){ // 设置标签
//                    taskItem.setTagResult(JSONUtil.toJsonStr(batchDTO.getManualTags()));
//                }
                return taskItem;
            }).toList();
            getBaseMapper().BatchWithInsert(rows);
            return rows;
        }, executor)).toList();
        log.info("新增任务项: {}", items);
        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]))
                .whenComplete((v, e) -> {
                    log.info("新增任务项完成: {}", v);
                    // 开始发送RocketMq消息
                    if (e != null){
                        log.error("新增任务项失败: {}", e.getMessage());
                        removeById(task.getId());
                        return;
                    }

                    // 拿到所有任务项
                    List<LabelTaskItem> allRows = futures.stream()
                            .flatMap(f -> f.join().stream())
                            .toList();
                    log.info("新增任务项完成: {}", allRows);

                    for (LabelTaskItem row : allRows){
                        String keys = task.getId() + ":" + row.getId();
                        Map<String, Object> mapRes = new HashMap<>();
                        mapRes.put("taskId", task.getId());
                        mapRes.put("itemId", row.getId());
                        mapRes.put("rawContent", row.getRawContent());
                        mapRes.put("materialId", row.getMaterialId());
                        mapRes.put("mode", task.getMode());
                        if (batchDTO.getMode().equals("MANUAL_BATCH")){
                            mapRes.put("manualTags", JSONUtil.toJsonStr(batchDTO.getManualTags()));
                        }
                        String str = JSONUtil.toJsonStr(
                                mapRes
                        );
                        // 发送任务消息
                        sendTaskMessage(task.getMode(),keys, str);
                    }


                });
        return Result.success(task.getId());
    }

    @Override
    public Result getTaskProcess(Long id) {
        String key = "task:progress:" + id;
        if (stringRedisTemplate.hasKey(key)){
            HashOperations<String, Object, Object> redis = stringRedisTemplate.opsForHash();
            Map<Object, Object> objects = redis.entries(key);
            log.info("从缓存中获取任务进度: {}", objects);
            return Result.success(objects);
        }

        // 查找数据库
        LabelTask task = getById(id);
        Map<String, String> result = Map.of(
                "done", String.valueOf(task.getDoneCount()),
                "total", String.valueOf(task.getTotalCount()),
                "fail", String.valueOf(task.getFailCount()),
                "status", String.valueOf(task.getStatus())
        );
        // 重构缓存
        stringRedisTemplate.opsForHash().putAll(key, result);
        return Result.success(result);
    }

    // 获取当前登录用户
    private Integer getCurrentUser() {
        Subject subject = SecurityUtils.getSubject();
        Emp emp = (Emp) subject.getPrincipal();
        if (emp == null) {
            return null;
        }
        return emp.getId();
    }

    public void sendTaskMessage(String mode, String keys, String message) {
        Message msg = new Message("tag-task-topic", mode, keys, message.getBytes(StandardCharsets.UTF_8));        try {
            producer.send(msg);
        } catch (Exception e) {
            log.error("发送任务消息失败: {}", e.getMessage());
        }
    }


}
