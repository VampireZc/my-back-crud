package com.zc.mybackcrud.pojo;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class Permission {
    private Integer id;
    private String name;
    private String code;
    private String module;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
