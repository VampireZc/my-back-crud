package com.zc.mybackcrud.pojo.Shard;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ShardTagFailItem {
  @TableId(type = IdType.AUTO)
  private Long id;
  private Long taskId;
  private Long shardId;
  private Long shardNo;
  private Long lineNo;
  private String materialId;
  private String rawContent;
  private String errMsg;
  private java.sql.Timestamp createTime;

}
