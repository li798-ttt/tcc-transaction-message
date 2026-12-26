package com.crm.tcc.config;

import org.redisson.Redisson;
import org.redisson.api.RedissonClient;
import org.redisson.config.Config;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Redisson客户端配置
 * 基于Spring Redis配置构建Redisson实例，提供分布式锁、阻塞队列等能力
 * 采用单节点模式，适配大多数业务场景，集群模式可按需扩展
 */
@Configuration
public class RedissonConfig {

    @Value("${spring.redis.host}")
    private String redisHost;

    @Value("${spring.redis.port}")
    private String redisPort;

    @Value("${spring.redis.database}")
    private int redisDatabase;

    /**
     * 创建Redisson客户端Bean
     * 配置单节点地址与数据库编号，使用默认序列化机制
     *
     * @return Redisson客户端实例
     */
    @Bean
    public RedissonClient redissonClient() {
        Config config = new Config();
        String address = "redis://" + redisHost + ":" + redisPort;
        config.useSingleServer()
                .setAddress(address)
                .setDatabase(redisDatabase);
        return Redisson.create(config);
    }
}
