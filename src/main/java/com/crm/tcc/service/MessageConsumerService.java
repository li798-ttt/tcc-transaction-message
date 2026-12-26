package com.crm.tcc.service;

import com.alibaba.fastjson.JSON;
import com.crm.tcc.common.constant.MessageConstant;
import com.crm.tcc.entity.TransactionMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RBlockingQueue;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Service;

import javax.annotation.PostConstruct;
import javax.annotation.PreDestroy;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * 消息消费端基础服务
 * 启动后台线程持续监听Redis阻塞队列，拉取消息并分发处理
 * 提供幂等校验能力，保证消息不被重复消费
 * 具体业务消费逻辑由各业务方实现该类扩展或通过回调方式注入
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MessageConsumerService {

    private final RedissonClient redissonClient;
    private final TransactionMessageService messageService;

    /**
     * 消费线程池，单线程消费保证队列顺序性
     * 如需提升消费能力，可按主题拆分多个消费线程
     */
    private ExecutorService consumerExecutor;

    /**
     * 服务启动时初始化消费线程
     * 启动后台线程持续拉取队列消息
     */
    @PostConstruct
    public void init() {
        consumerExecutor = Executors.newSingleThreadExecutor(r -> {
            Thread thread = new Thread(r);
            thread.setName("tcc-message-consumer");
            thread.setDaemon(true);
            return thread;
        });
        consumerExecutor.submit(this::startConsume);
        log.info("消息消费线程已启动");
    }

    /**
     * 服务停止时优雅关闭消费线程
     * 等待正在处理的消息完成后再退出
     */
    @PreDestroy
    public void destroy() {
        if (consumerExecutor != null && !consumerExecutor.isShutdown()) {
            consumerExecutor.shutdown();
            try {
                consumerExecutor.awaitTermination(30, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                log.warn("消费线程关闭被中断");
            }
        }
        log.info("消息消费线程已关闭");
    }

    /**
     * 启动消费循环
     * 持续从队列中阻塞拉取消息，拉取到消息后执行消费逻辑
     * 异常捕获保证消费线程不会因单条消息异常而终止
     */
    private void startConsume() {
        // 演示默认消费crm_order主题，实际业务可按主题配置多个消费者
        String topic = "crm_order";
        String queueKey = MessageConstant.MESSAGE_QUEUE_PREFIX + topic;
        RBlockingQueue<String> queue = redissonClient.getBlockingQueue(queueKey);
        while (!Thread.currentThread().isInterrupted()) {
            try {
                // 阻塞拉取消息，超时时间10秒，循环检查线程中断状态
                String messageJson = queue.poll(10, TimeUnit.SECONDS);
                if (messageJson == null) {
                    continue;
                }
                TransactionMessage message = JSON.parseObject(messageJson, TransactionMessage.class);
                if (message == null || message.getMessageId() == null) {
                    log.warn("队列中拉取到无效消息，跳过");
                    continue;
                }
                // 幂等校验：检查消息是否已消费
                if (checkIdempotent(message.getMessageId())) {
                    log.info("消息已消费，跳过重复消息，messageId：{}", message.getMessageId());
                    continue;
                }
                // 执行具体业务消费逻辑
                boolean consumeResult = doConsume(message);
                if (consumeResult) {
                    // 消费成功，标记幂等与消费状态
                    markConsumed(message.getMessageId());
                    messageService.confirmConsume(message.getMessageId());
                    log.debug("消息消费成功，messageId：{}", message.getMessageId());
                } else {
                    // 消费失败，标记失败状态等待重试
                    messageService.markConsumeFailed(message.getMessageId(), "消费逻辑执行失败");
                }
            } catch (InterruptedException e) {
                log.info("消费线程被中断，退出消费循环");
                Thread.currentThread().interrupt();
                break;
            } catch (Exception e) {
                log.error("消息消费异常", e);
                // 异常休眠1秒，避免异常循环导致CPU占用过高
                try {
                    TimeUnit.SECONDS.sleep(1);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
    }

    /**
     * 幂等校验
     * 检查Redis中是否存在该消息的消费标记
     * 存在则说明已消费，返回true；不存在则返回false
     *
     * @param messageId 消息ID
     * @return 是否已消费
     */
    private boolean checkIdempotent(String messageId) {
        String key = MessageConstant.CONSUME_IDEMPOTENT_PREFIX + messageId;
        return redissonClient.getBucket(key).isExists();
    }

    /**
     * 标记消息已消费
     * 写入Redis幂等键，设置过期时间避免永久占用内存
     *
     * @param messageId 消息ID
     */
    private void markConsumed(String messageId) {
        String key = MessageConstant.CONSUME_IDEMPOTENT_PREFIX + messageId;
        redissonClient.getBucket(key).set("", MessageConstant.IDEMPOTENT_EXPIRE_SECONDS, TimeUnit.SECONDS);
    }

    /**
     * 执行具体消费逻辑
     * 此处为默认演示实现，实际业务需重写该方法或通过策略模式分发
     *
     * @param message 消息实体
     * @return 消费是否成功
     */
    protected boolean doConsume(TransactionMessage message) {
        // 演示逻辑：打印消息内容，默认消费成功
        log.info("处理消息业务逻辑，messageId：{}，消息体：{}", message.getMessageId(), message.getMessageBody());
        return true;
    }
}
