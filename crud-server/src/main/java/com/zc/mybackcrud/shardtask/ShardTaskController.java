package com.zc.mybackcrud.shardtask;

import com.zc.mybackcrud.pojo.PageResult;
import com.zc.mybackcrud.pojo.Result;
import com.zc.mybackcrud.pojo.Shard.CreateShardTaskDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 千万级文件切片打标独立接口（与旧 /tasks/* 完全解耦）
 */
@RestController
@RequestMapping("/shard-tasks")
@RequiredArgsConstructor
public class ShardTaskController {

    private final ShardTaskService shardTaskService;

    /** 1. 提交千万级文件切片任务（仅传约 200B 文件路径指针） */
    @PostMapping
    public Result createShardTask(@RequestBody CreateShardTaskDTO dto) {
        return shardTaskService.createShardTask(dto);
    }

    /** 2. 分页查询切片任务列表 */
    @GetMapping
    public PageResult listTasks(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize,
            @RequestParam(required = false) String mode,
            @RequestParam(required = false) String status
    ) {
        return shardTaskService.listTasks(page, pageSize, mode, status);
    }

    /** 3. 查询两段式实时进度（SPLITTING 按字节 / RUNNING 按分片聚合） */
    @GetMapping("/{taskId}/progress")
    public Result getTaskProgress(@PathVariable Long taskId) {
        return shardTaskService.getTaskProgress(taskId);
    }

    /** 4. 分页查询分片监控列表 */
    @GetMapping("/{taskId}/shards")
    public PageResult listShards(
            @PathVariable Long taskId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize,
            @RequestParam(required = false) String status
    ) {
        return shardTaskService.listShards(taskId, page, pageSize, status);
    }

    /** 5. 分页查询失败异常明细列表 */
    @GetMapping("/{taskId}/fail-items")
    public PageResult listFailItems(
            @PathVariable Long taskId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize
    ) {
        return shardTaskService.listFailItems(taskId, page, pageSize);
    }
}
