package com.zc.mybackcrud.pojo.VO;

import lombok.Builder;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@Builder
public class TaskVO implements Serializable {
    private Long id;
    private String taskName;
    private String mode;
    private String process; // 进度
    private String status;
    private LocalDateTime createTime;
}
