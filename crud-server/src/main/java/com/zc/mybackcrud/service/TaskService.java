package com.zc.mybackcrud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.zc.mybackcrud.pojo.DTO.BatchDTO;
import com.zc.mybackcrud.pojo.LabelTask;
import com.zc.mybackcrud.pojo.PageResult;
import com.zc.mybackcrud.pojo.Result;
import org.springframework.data.redis.stream.Task;

public interface TaskService extends IService<LabelTask> {
    // 获取任务列表
    PageResult getTaskList(int page, int pageSize, String mode, String status);

    // 获取任务项列表
    PageResult getTaskItems(Long id, int page, int pageSize);

    // 添加任务
    Result addTask(BatchDTO batchDTO);

    // 查询任务进度
    Result getTaskProcess(Long id);
}
