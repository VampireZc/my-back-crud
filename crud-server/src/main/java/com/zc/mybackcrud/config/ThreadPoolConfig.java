package com.zc.mybackcrud.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

@Configuration
public class ThreadPoolConfig {

    @Bean(destroyMethod = "shutdown")
    public ThreadPoolExecutor InsertItemPoolExecutor() {
        return new ThreadPoolExecutor(
                2,
                4,
                60,
                TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(64),
                r -> new Thread(r, "broadcast-" + System.nanoTime()),
                new ThreadPoolExecutor.AbortPolicy() // 拒绝策略 （ 默认 ）
        );
    }
}
