package com.zc.mybackcrud.pojo;

import java.io.Serializable;
import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 
 * @TableName label_task
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LabelTask implements Serializable {
    /**
     * 主键
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 任务名称
     */
    private String taskName;

    /**
     * MANUAL_BATCH / AI_AUTO
     */
    private String mode;

    /**
     * 数量
     */
    private Integer totalCount;

    /**
     * 完成数量
     */
    private Integer doneCount;

    /**
     * 失败数量
     */
    private Integer failCount;

    /**
     * PENDING/RUNNING/DONE/PARTIAL_FAIL
     */
    private String status;

    /**
     * 创建人
     */
    private Integer creatorId;

    /**
     * 创建时间
     */
    private Date creatorTime;

    /**
     * 更新时间
     */
    private Date updateTime;

    private static final long serialVersionUID = 1L;
}