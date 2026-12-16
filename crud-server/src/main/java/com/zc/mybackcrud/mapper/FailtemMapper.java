package com.zc.mybackcrud.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zc.mybackcrud.pojo.Shard.ShardTagFailItem;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface FailtemMapper extends BaseMapper<ShardTagFailItem> {
}
