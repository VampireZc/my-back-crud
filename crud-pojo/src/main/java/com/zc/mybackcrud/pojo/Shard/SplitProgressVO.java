package com.zc.mybackcrud.pojo.Shard;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * SPLITTING 阶段按字节统计的实时扫描落片进度（存内存 Map，零数据库写压力）
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SplitProgressVO {
    private Integer splitPercent;
    private Long scannedBytes;
    private Long fileSizeBytes;
    private Long scannedRows;
    private Long createdShards;
}
