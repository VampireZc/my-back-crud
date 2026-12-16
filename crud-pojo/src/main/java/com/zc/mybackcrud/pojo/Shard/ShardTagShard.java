package com.zc.mybackcrud.pojo.Shard;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Builder
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ShardTagShard {
  @TableId(type = IdType.AUTO)
  private Long id;
  private Long taskId;
  private Long shardNo;
  private Long startOffset;
  private Long endOffset;
  private Long startLineNo;
  private Long rowCount;
  private Long doneCount;
  private Long failCount;
  private String status;
  private Long retryCount;
  private String errMsg;
  private java.sql.Timestamp updateTime;
}
