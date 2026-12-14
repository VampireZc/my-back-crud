package com.zc.mybackcrud.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zc.mybackcrud.pojo.LabelTask;
import com.zc.mybackcrud.pojo.LabelTaskItem;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface TaskMapper extends BaseMapper<LabelTask> {
    int BatchWithInsert(@Param("rows") List<LabelTaskItem> rows);
}
