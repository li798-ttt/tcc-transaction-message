package com.crm.tcc.consumer;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.crm.tcc.entity.TransactionMessage;
import com.crm.tcc.service.MessageConsumerService;
import com.crm.tcc.service.TransactionMessageService;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Component;

/**
 * CRM订单消息消费者示例
 * 继承基础消费服务，重写业务消费逻辑
 * 演示订单创建消息的消费处理流程，实际业务按场景扩展
 */
@Slf4j
@Component
public class DemoMessageConsumer extends MessageConsumerService {

    /**
     * 构造方法，透传基础消费服务依赖
     *
     * @param redissonClient Redisson客户端
     * @param messageService 事务消息服务
     */
    public DemoMessageConsumer(RedissonClient redissonClient, TransactionMessageService messageService) {
        super(redissonClient, messageService);
    }

    /**
     * 订单消息消费逻辑
     * 解析消息体中的订单数据，执行对应业务处理
     *
     * @param message 消息实体
     * @return 消费是否成功
     */
    @Override
    protected boolean doConsume(TransactionMessage message) {
        try {
            // 解析消息体
            JSONObject messageBody = JSON.parseObject(message.getMessageBody());
            String orderId = messageBody.getString("orderId");
            String userId = messageBody.getString("userId");
            Integer amount = messageBody.getInteger("amount");
            // 执行业务逻辑：例如更新用户积分、发送通知、同步下游系统等
            log.info("处理订单创建消息，订单ID：{}，用户ID：{}，订单金额：{}", orderId, userId, amount);
            // TODO 实际业务逻辑实现
            // 业务处理成功返回true，失败返回false触发重试
            return true;
        } catch (Exception e) {
            log.error("订单消息消费异常，messageId：{}", message.getMessageId(), e);
            return false;
        }
    }
}
