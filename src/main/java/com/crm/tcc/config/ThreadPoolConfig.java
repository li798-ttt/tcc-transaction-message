package com.crm.tcc.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.ThreadPoolExecutor;

/**
 * 异步线程池配置
 * 用于消息异步投递、消费等场景，提升系统并发处理能力
 * 采用自定义线程池，避免使用默认线程池导致的资源不可控问题
 */
@Configuration
@EnableAsync
public class ThreadPoolConfig {

    @Value("${tcc-message.thread-pool.core-pool-size}")
    private int corePoolSize;

    @Value("${tcc-message.thread-pool.max-pool-size}")
    private int maxPoolSize;

    @Value("${tcc-message.thread-pool.queue-capacity}")
    private int queueCapacity;

    @Value("${tcc-message.thread-pool.keep-alive-seconds}")
    private int keepAliveSeconds;

    /**
     * 消息处理专用线程池
     * 核心线程常驻，队列满后扩容至最大线程，拒绝策略采用调用者运行
     * 调用者运行策略可保证任务不丢失，同时起到流量削峰作用
     *
     * @return 线程池任务执行器
     */
    @Bean("messageTaskExecutor")
    public ThreadPoolTaskExecutor messageTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(corePoolSize);
        executor.setMaxPoolSize(maxPoolSize);
        executor.setQueueCapacity(queueCapacity);
        executor.setKeepAliveSeconds(keepAliveSeconds);
        executor.setThreadNamePrefix("tcc-message-");
        // 拒绝策略：由调用线程执行任务，避免任务丢失
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.initialize();
        return executor;
    }
}
