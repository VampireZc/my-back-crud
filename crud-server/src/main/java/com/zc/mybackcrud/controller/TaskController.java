package com.zc.mybackcrud.controller;

import com.zc.mybackcrud.pojo.DTO.BatchDTO;
import com.zc.mybackcrud.pojo.PageResult;
import com.zc.mybackcrud.pojo.Result;
import com.zc.mybackcrud.service.TaskService;
import lombok.RequiredArgsConstructor;
import org.apache.shiro.authz.annotation.RequiresPermissions;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/tasks")
@RequiredArgsConstructor
public class TaskController {
    private final TaskService taskService;

    @GetMapping
    public PageResult getTaskList(
            @RequestParam int page,
            @RequestParam( defaultValue = "10" ) int pageSize,
            @RequestParam( required = false ) String mode,
            @RequestParam(required = false) String status
    ){
        return taskService.getTaskList(page, pageSize, mode, status);
    }

    @GetMapping("/{id}/items")
    public PageResult getTaskItems(
            @PathVariable Long id,
            @RequestParam int page,
            @RequestParam( defaultValue = "10" ) int pageSize
    ){
        return taskService.getTaskItems(id, page, pageSize);
    }

    @PostMapping("/batch-tag")
    // @RequiresPermissions("task:add")
    public Result addTask(@RequestBody BatchDTO batchDTO){
        return taskService.addTask(batchDTO);
    }

    @GetMapping("/{id}/progress")
    public Result getTaskProcess(@PathVariable Long id){
        return taskService.getTaskProcess(id);
    }
}
