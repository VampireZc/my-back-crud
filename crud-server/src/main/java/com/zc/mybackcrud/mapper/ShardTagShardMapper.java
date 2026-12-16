package com.zc.mybackcrud.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zc.mybackcrud.pojo.Shard.ShardAggregateVO;
import com.zc.mybackcrud.pojo.Shard.ShardTagShard;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface ShardTagShardMapper extends BaseMapper<ShardTagShard> {

    /**
     * 批量插入分片记录并自动回填自增主键 id
     */
    int batchInsert(@Param("list") List<ShardTagShard> list);

    /**
     * 按 task_id 聚合统计分片进度与行级完成数（走 idx_task_status 索引，约 1~2ms）
     */
    ShardAggregateVO aggregateByTaskId(@Param("taskId") Long taskId);
}
