package com.zc.mybackcrud.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zc.mybackcrud.pojo.Shard.ShardTagFailItem;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface ShardTagFailItemMapper extends BaseMapper<ShardTagFailItem> {

    /**
     * 批量幂等写入失败异常行（配合 uk_task_line 唯一索引，分片重试不报主键冲突）
     */
    int batchInsertIgnore(@Param("list") List<ShardTagFailItem> list);
}
