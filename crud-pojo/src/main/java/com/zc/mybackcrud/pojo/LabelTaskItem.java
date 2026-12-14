package com.zc.mybackcrud.pojo;


import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LabelTaskItem {
  @TableId(type = IdType.AUTO)
  private Long id;
  private Long taskId;
  private String materialId;
  private String rawContent;
  private String tagResult;
  private String status;
  private Long retryCount;
  private String errMsg;
  private LocalDateTime updateTime;
}
