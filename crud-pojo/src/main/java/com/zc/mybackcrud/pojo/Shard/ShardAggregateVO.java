package com.zc.mybackcrud.pojo.Shard;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 分片表聚合统计结果（由单条索引聚合 SQL 映射，供进度查询与任务收口共用）
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ShardAggregateVO {
    private Long totalShards;
    private Long doneShards;
    private Long failShards;
    private Long totalDone;
    private Long totalFail;
}
