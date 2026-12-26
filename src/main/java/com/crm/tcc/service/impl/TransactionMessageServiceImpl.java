package com.crm.tcc.service.impl;

import com.alibaba.fastjson.JSON;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.crm.tcc.common.constant.MessageConstant;
import com.crm.tcc.common.enums.MessageStatusEnum;
import com.crm.tcc.common.enums.ResultCode;
import com.crm.tcc.common.exception.BusinessException;
import com.crm.tcc.entity.TransactionMessage;
import com.crm.tcc.mapper.TransactionMessageMapper;
import com.crm.tcc.service.TransactionMessageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RBlockingQueue;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * 事务消息核心服务实现类
 * 实现TCC事务消息全流程逻辑，包含状态流转、幂等控制、并发安全等核心能力
 * 采用数据库持久化 + Redis队列的双载体架构，兼顾可靠性与高吞吐
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TransactionMessageServiceImpl implements TransactionMessageService {

    private final TransactionMessageMapper messageMapper;
    private final RedissonClient redissonClient;

    @Value("${tcc-message.max-retry-count}")
    private int maxRetryCount;

    @Value("${tcc-message.retry-interval-base}")
    private int retryIntervalBase;

    /**
     * 发送半消息（Try阶段）
     * 校验参数合法性，生成唯一消息ID，持久化消息至数据库
     * 通过数据库唯一索引实现发送幂等，重复发送直接返回已有消息
     *
     * @param message 消息实体
     * @return 保存后的消息实体
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public TransactionMessage sendHalfMessage(TransactionMessage message) {
        // 参数基础校验
        if (message == null || message.getTopic() == null || message.getMessageBody() == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR);
        }
        // 若未传入消息ID，自动生成全局唯一ID
        if (message.getMessageId() == null || message.getMessageId().trim().length() == 0) {
            message.setMessageId(UUID.randomUUID().toString().replace("-", ""));
        }
        // 初始化消息状态与基础字段
        message.setStatus(MessageStatusEnum.PENDING_CONFIRM.getCode());
        message.setRetryCount(0);
        message.setCreateTime(LocalDateTime.now());
        message.setUpdateTime(LocalDateTime.now());
        try {
            messageMapper.insert(message);
            log.info("半消息发送成功，messageId：{}，topic：{}", message.getMessageId(), message.getTopic());
        } catch (Exception e) {
            // 唯一索引冲突，说明消息已存在，直接查询返回
            if (e.getMessage() != null && e.getMessage().contains("uk_message_id")) {
                log.warn("半消息重复发送，messageId：{}，直接返回已有消息", message.getMessageId());
                return getByMessageId(message.getMessageId());
            }
            log.error("半消息发送失败，messageId：{}", message.getMessageId(), e);
            throw new BusinessException(ResultCode.SYSTEM_ERROR.getCode(), "消息存储失败");
        }
        return message;
    }

    /**
     * 确认消息（Confirm阶段）
     * 加分布式锁保证并发安全，校验状态合法性，更新为已确认状态
     * 确认成功后异步投递消息至队列，提升接口响应速度
     *
     * @param messageId 消息唯一ID
     * @return 操作是否成功
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean confirmMessage(String messageId) {
        if (messageId == null || messageId.trim().length() == 0) {
            throw new BusinessException(ResultCode.PARAM_ERROR);
        }
        String lockKey = MessageConstant.MESSAGE_LOCK_PREFIX + messageId;
        RLock lock = redissonClient.getFairLock(lockKey);
        try {
            // 尝试获取分布式锁，避免并发确认导致状态异常
            boolean lockAcquired = lock.tryLock(MessageConstant.LOCK_EXPIRE_SECONDS, TimeUnit.SECONDS);
            if (!lockAcquired) {
                log.warn("消息确认获取锁失败，messageId：{}", messageId);
                throw new BusinessException(ResultCode.SYSTEM_ERROR.getCode(), "系统繁忙，请稍后重试");
            }
            TransactionMessage message = getByMessageId(messageId);
            if (message == null) {
                throw new BusinessException(ResultCode.MESSAGE_NOT_EXIST);
            }
            // 状态校验：仅待确认状态允许执行确认操作
            if (!MessageStatusEnum.PENDING_CONFIRM.getCode().equals(message.getStatus())) {
                log.warn("消息状态异常，无法确认，messageId：{}，当前状态：{}", messageId, message.getStatus());
                // 已确认状态直接返回成功，保证接口幂等
                if (MessageStatusEnum.CONFIRMED.getCode().equals(message.getStatus())
                        || MessageStatusEnum.DELIVERED.getCode().equals(message.getStatus())) {
                    return true;
                }
                throw new BusinessException(ResultCode.MESSAGE_STATUS_ERROR);
            }
            // 更新消息状态为已确认
            message.setStatus(MessageStatusEnum.CONFIRMED.getCode());
            message.setUpdateTime(LocalDateTime.now());
            int rows = messageMapper.updateById(message);
            if (rows > 0) {
                log.info("消息确认成功，开始异步投递，messageId：{}", messageId);
                // 异步投递消息至队列
                deliverMessage(message);
            }
            return rows > 0;
        } catch (InterruptedException e) {
            log.error("消息确认锁等待中断，messageId：{}", messageId, e);
            Thread.currentThread().interrupt();
            throw new BusinessException(ResultCode.SYSTEM_ERROR);
        } finally {
            // 释放锁
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    /**
     * 取消消息（Cancel阶段）
     * 业务事务回滚时调用，将消息标记为已取消状态
     * 取消后的消息不再参与投递，事务回滚完成
     *
     * @param messageId 消息唯一ID
     * @return 操作是否成功
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean cancelMessage(String messageId) {
        if (messageId == null || messageId.trim().length() == 0) {
            throw new BusinessException(ResultCode.PARAM_ERROR);
        }
        String lockKey = MessageConstant.MESSAGE_LOCK_PREFIX + messageId;
        RLock lock = redissonClient.getFairLock(lockKey);
        try {
            boolean lockAcquired = lock.tryLock(MessageConstant.LOCK_EXPIRE_SECONDS, TimeUnit.SECONDS);
            if (!lockAcquired) {
                throw new BusinessException(ResultCode.SYSTEM_ERROR.getCode(), "系统繁忙，请稍后重试");
            }
            TransactionMessage message = getByMessageId(messageId);
            if (message == null) {
                throw new BusinessException(ResultCode.MESSAGE_NOT_EXIST);
            }
            // 状态校验：仅待确认状态允许取消
            if (!MessageStatusEnum.PENDING_CONFIRM.getCode().equals(message.getStatus())) {
                if (MessageStatusEnum.CANCELED.getCode().equals(message.getStatus())) {
                    return true;
                }
                log.warn("消息状态异常，无法取消，messageId：{}，当前状态：{}", messageId, message.getStatus());
                throw new BusinessException(ResultCode.MESSAGE_STATUS_ERROR);
            }
            message.setStatus(MessageStatusEnum.CANCELED.getCode());
            message.setUpdateTime(LocalDateTime.now());
            message.setRemark("业务事务取消");
            int rows = messageMapper.updateById(message);
            log.info("消息取消成功，messageId：{}", messageId);
            return rows > 0;
        } catch (InterruptedException e) {
            log.error("消息取消锁等待中断，messageId：{}", messageId, e);
            Thread.currentThread().interrupt();
            throw new BusinessException(ResultCode.SYSTEM_ERROR);
        } finally {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    /**
     * 异步投递消息至Redis队列
     * 使用自定义线程池执行，不阻塞确认接口返回
     * 投递成功后更新消息状态为已投递
     *
     * @param message 消息实体
     */
    @Async("messageTaskExecutor")
    @Override
    public void deliverMessage(TransactionMessage message) {
        if (message == null) {
            return;
        }
        try {
            String queueKey = MessageConstant.MESSAGE_QUEUE_PREFIX + message.getTopic();
            RBlockingQueue<String> queue = redissonClient.getBlockingQueue(queueKey);
            // 将消息序列化为JSON字符串入队
            String messageJson = JSON.toJSONString(message);
            boolean offerResult = queue.offer(messageJson, 3, TimeUnit.SECONDS);
            if (offerResult) {
                // 投递成功，更新状态为已投递
                message.setStatus(MessageStatusEnum.DELIVERED.getCode());
                message.setUpdateTime(LocalDateTime.now());
                messageMapper.updateById(message);
                log.info("消息投递至队列成功，messageId：{}，topic：{}", message.getMessageId(), message.getTopic());
            } else {
                // 入队失败，标记为消费失败等待重试
                log.warn("消息入队超时，标记为待重试，messageId：{}", message.getMessageId());
                markConsumeFailed(message.getMessageId(), "队列投递超时");
            }
        } catch (Exception e) {
            log.error("消息投递异常，messageId：{}", message.getMessageId(), e);
            markConsumeFailed(message.getMessageId(), "投递异常：" + e.getMessage());
        }
    }

    /**
     * 消费确认
     * 消费端处理成功后调用，更新消息状态为已消费
     * 完成消息生命周期，后续定时任务不再处理
     *
     * @param messageId 消息唯一ID
     * @return 操作是否成功
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean confirmConsume(String messageId) {
        if (messageId == null || messageId.trim().length() == 0) {
            throw new BusinessException(ResultCode.PARAM_ERROR);
        }
        TransactionMessage message = getByMessageId(messageId);
        if (message == null) {
            throw new BusinessException(ResultCode.MESSAGE_NOT_EXIST);
        }
        // 已消费状态直接返回，保证幂等
        if (MessageStatusEnum.CONSUMED.getCode().equals(message.getStatus())) {
            return true;
        }
        message.setStatus(MessageStatusEnum.CONSUMED.getCode());
        message.setUpdateTime(LocalDateTime.now());
        int rows = messageMapper.updateById(message);
        log.info("消息消费确认成功，messageId：{}", messageId);
        return rows > 0;
    }

    /**
     * 标记消费失败
     * 累加重试次数，按指数退避计算下次重试时间
     * 达到最大重试次数后不再安排重试，需人工介入
     *
     * @param messageId  消息唯一ID
     * @param failReason 失败原因
     * @return 操作是否成功
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean markConsumeFailed(String messageId, String failReason) {
        TransactionMessage message = getByMessageId(messageId);
        if (message == null) {
            return false;
        }
        int newRetryCount = message.getRetryCount() + 1;
        message.setStatus(MessageStatusEnum.CONSUME_FAILED.getCode());
        message.setRetryCount(newRetryCount);
        message.setUpdateTime(LocalDateTime.now());
        message.setRemark("失败原因：" + failReason);
        // 未达最大重试次数，计算下次重试时间，指数退避
        if (newRetryCount < maxRetryCount) {
            // 重试间隔 = 基础间隔 * 2的(重试次数-1)次方
            int intervalSeconds = retryIntervalBase * (1 << (newRetryCount - 1));
            message.setNextRetryTime(LocalDateTime.now().plusSeconds(intervalSeconds));
            log.info("消息消费失败，安排第{}次重试，messageId：{}，下次重试时间：{}",
                    newRetryCount, messageId, message.getNextRetryTime());
        } else {
            // 达到最大重试次数，不再自动重试
            message.setNextRetryTime(null);
            log.warn("消息达到最大重试次数，停止自动重试，messageId：{}", messageId);
        }
        return messageMapper.updateById(message) > 0;
    }

    /**
     * 根据消息ID查询消息
     *
     * @param messageId 消息唯一ID
     * @return 消息实体
     */
    @Override
    public TransactionMessage getByMessageId(String messageId) {
        return messageMapper.selectOne(
                new LambdaQueryWrapper<TransactionMessage>()
                        .eq(TransactionMessage::getMessageId, messageId)
        );
    }

    /**
     * 事务回查处理
     * 针对超时未确认的消息，回调业务方查询事务状态
     * 此处为抽象实现，实际接入时需根据bizType路由调用对应业务方回查接口
     * 演示环境默认按取消处理，生产环境需替换为真实回查逻辑
     *
     * @param message 待回查消息
     */
    @Override
    public void handleTransactionCheck(TransactionMessage message) {
        log.info("执行事务回查，messageId：{}，bizType：{}，bizId：{}",
                message.getMessageId(), message.getBizType(), message.getBizId());
        // TODO 实际业务中根据bizType调用对应业务系统的事务回查接口
        // 回查结果为事务提交成功则调用confirmMessage
        // 回查结果为事务回滚则调用cancelMessage
        // 回查异常则不处理，等待下次定时任务再次回查
        // 演示逻辑：默认标记为取消，避免消息长期挂起
        cancelMessage(message.getMessageId());
    }
}
