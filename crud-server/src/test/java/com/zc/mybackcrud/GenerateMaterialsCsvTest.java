package com.zc.mybackcrud;

import com.zc.mybackcrud.pojo.Shard.ShardTagShard;
import org.junit.jupiter.api.Test;

import java.io.BufferedWriter;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;

public class GenerateMaterialsCsvTest {

    @Test
    void generate100k() throws IOException {
        generateCsv("/tmp/materials_100k.csv", 100_000);
    }

    @Test
    void generate1m() throws IOException {
        generateCsv("/tmp/materials_1m.csv", 1_000_000);
    }

    @Test
    void generate10m() throws IOException {
        generateCsv("/tmp/materials_10m.csv", 10_000_000);
    }

    private void generateCsv(String filePath, int totalRows) throws IOException {
        long start = System.currentTimeMillis();
        Path path = Path.of(filePath);
        if (path.getParent() != null) {
            Files.createDirectories(path.getParent());
        }

        StringBuilder line = new StringBuilder(128);
        try (BufferedWriter bw = new BufferedWriter(
                new OutputStreamWriter(new FileOutputStream(filePath), StandardCharsets.UTF_8),
                1024 * 1024)) { // 1MB 写缓冲
            bw.write("material_id,raw_content\n");
            for (int i = 1; i <= totalRows; i++) {
                line.setLength(0);
                appendMaterialId(line, i);
                if (i % 1000 == 0) {
                    line.append(",[ERROR] 异常素材样本 #").append(i).append(" 触发片内异常隔离\n");
                } else {
                    line.append(",2026夏季冰丝透气短袖T恤 男士宽松纯棉限时满减 样本#").append(i).append('\n');
                }
                bw.write(line.toString());
            }
        }

        long cost = System.currentTimeMillis() - start;
        double sizeMb = Files.size(path) / (1024.0 * 1024.0);
        System.out.printf("生成完成：%s | 共 %,d 行 | 大小 %.2f MB | 耗时 %d ms%n",
                filePath, totalRows, sizeMb, cost);
    }

    private void appendMaterialId(StringBuilder sb, int id) {
        sb.append("MAT-");
        String s = Integer.toString(id);
        for (int k = s.length(); k < 8; k++) {
            sb.append('0');
        }
        sb.append(s);
    }
}