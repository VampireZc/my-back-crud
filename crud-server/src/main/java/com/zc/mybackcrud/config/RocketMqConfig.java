package com.zc.mybackcrud.config;

import org.apache.rocketmq.client.producer.DefaultMQProducer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RocketMqConfig {

    @Value("${rocketmq.producer.group}")
    String producerGroupName;

    @Value("${rocketmq.name-server}")
    String nameServer;

    @Value("${rocketmq.producer.send-timeout-ms}")
    int sendTimeoutMs;

    @Value("${rocketmq.producer.retry-times-when-send-failed}")
    int retryTimesWhenSendFailed;
    @Bean(initMethod = "start", destroyMethod = "shutdown")
    public DefaultMQProducer defaultMQProducer() {
        DefaultMQProducer producer = new DefaultMQProducer();
        producer.setProducerGroup(producerGroupName);
        producer.setNamesrvAddr(nameServer); // 设置NameServer地址
        producer.setSendMsgTimeout(sendTimeoutMs); // 设置发送超时时间
        producer.setRetryTimesWhenSendFailed(retryTimesWhenSendFailed); // 设置发送失败重试次数
        return producer;
    }

}
