package com.zc.mybackcrud.pojo.DTO;

import lombok.Data;

import java.util.List;

@Data
public class BatchDTO {
    private String taskName;
    private String mode;
    private List<String> manualTags;
    private List<ItemDTO> items;
    private String filePath;
    private Long shardSize;
}

