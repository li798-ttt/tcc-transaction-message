package com.crm.tcc.service;

import com.crm.tcc.entity.TransactionMessage;

/**
 * 事务消息核心服务接口
 * 定义TCC事务消息全生命周期的核心操作
 * 涵盖消息发送、确认、取消、投递、消费确认等核心能力
 */
public interface TransactionMessageService {

    /**
     * 发送半消息（Try阶段）
     * 将消息持久化到数据库，状态标记为待确认
     * 该操作具备幂等性，相同messageId重复发送不会重复存储
     *
     * @param message 消息实体
     * @return 保存后的消息实体
     */
    TransactionMessage sendHalfMessage(TransactionMessage message);

    /**
     * 确认消息（Confirm阶段）
     * 业务事务提交成功后调用，标记消息为已确认状态
     * 确认成功后异步将消息投递至Redis队列
     *
     * @param messageId 消息唯一ID
     * @return 操作是否成功
     */
    boolean confirmMessage(String messageId);

    /**
     * 取消消息（Cancel阶段）
     * 业务事务回滚时调用，标记消息为已取消状态
     * 取消后的消息不会被投递，事务回滚完成
     *
     * @param messageId 消息唯一ID
     * @return 操作是否成功
     */
    boolean cancelMessage(String messageId);

    /**
     * 投递消息至Redis队列
     * 已确认状态的消息写入对应主题的阻塞队列
     * 采用异步方式执行，提升确认接口响应速度
     *
     * @param message 消息实体
     */
    void deliverMessage(TransactionMessage message);

    /**
     * 消费确认
     * 消费端处理成功后调用，标记消息为已消费状态
     * 完成消息生命周期闭环
     *
     * @param messageId 消息唯一ID
     * @return 操作是否成功
     */
    boolean confirmConsume(String messageId);

    /**
     * 消费失败标记
     * 消费端处理异常时调用，标记消息为消费失败状态
     * 同时更新重试次数与下次重试时间
     *
     * @param messageId  消息唯一ID
     * @param failReason 失败原因
     * @return 操作是否成功
     */
    boolean markConsumeFailed(String messageId, String failReason);

    /**
     * 根据消息ID查询消息详情
     *
     * @param messageId 消息唯一ID
     * @return 消息实体，不存在返回null
     */
    TransactionMessage getByMessageId(String messageId);

    /**
     * 事务回查处理
     * 定时任务调用，针对超时未确认消息执行事务状态回查
     * 根据回查结果执行确认或取消操作
     *
     * @param message 待回查消息
     */
    void handleTransactionCheck(TransactionMessage message);
}
