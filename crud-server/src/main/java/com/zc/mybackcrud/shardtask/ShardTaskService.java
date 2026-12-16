package com.zc.mybackcrud.shardtask;

import com.zc.mybackcrud.pojo.PageResult;
import com.zc.mybackcrud.pojo.Result;
import com.zc.mybackcrud.pojo.Shard.CreateShardTaskDTO;

/**
 * 千万级文件切片打标独立 Service（与旧 TaskService 零耦合）
 */
public interface ShardTaskService {

    /** 提交千万级文件切片任务（校验文件 -> 落主表 SPLITTING -> 异步拆片发 MQ） */
    Result createShardTask(CreateShardTaskDTO dto);

    /** 分页查询切片主任务列表 */
    PageResult listTasks(int page, int pageSize, String mode, String status);

    /** 查询两段式实时进度（SPLITTING 按字节，RUNNING/DONE 按分片聚合） */
    Result getTaskProgress(Long taskId);

    /** 分页查询分片监控列表 */
    PageResult listShards(Long taskId, int page, int pageSize, String status);

    /** 分页查询失败异常明细列表 */
    PageResult listFailItems(Long taskId, int page, int pageSize);
}
