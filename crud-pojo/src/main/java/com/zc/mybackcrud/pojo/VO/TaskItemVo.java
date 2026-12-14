package com.zc.mybackcrud.pojo.VO;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TaskItemVo implements Serializable {
    private Long id;
    private String materialId;
    private String rawContent;
    private String tagResult;
    private String status;
    private Integer retryCount;
    private String errMsg;
    private LocalDateTime updateTime;
}
