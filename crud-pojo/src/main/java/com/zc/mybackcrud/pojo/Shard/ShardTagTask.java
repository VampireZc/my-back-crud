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
public class ShardTagTask {
  @TableId(type = IdType.AUTO)
  private Long id;
  private String taskName;
  private String mode;
  private String manualTags;
  private String filePath;
  private String outputPath;
  private Long shardSize;
  private Long totalCount;
  private Long doneCount;
  private Long failCount;
  private Long totalShards;
  private Long doneShards;
  private String status;
  private String errMsg;
  private Long creatorId;
  private java.sql.Timestamp createTime;
  private java.sql.Timestamp updateTime;

}
