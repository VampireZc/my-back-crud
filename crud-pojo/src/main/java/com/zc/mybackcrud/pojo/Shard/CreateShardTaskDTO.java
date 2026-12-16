package com.zc.mybackcrud.pojo.Shard;

import lombok.Data;

import java.util.List;

/**
 * 提交千万级文件切片任务入参（POST /shard-tasks）
 */
@Data
public class CreateShardTaskDTO {
    private String taskName;
    private String mode;
    private List<String> manualTags;
    private String filePath;
    private Integer shardSize;
}
