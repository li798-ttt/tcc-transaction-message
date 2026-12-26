package com.crm.tcc;

import com.alibaba.fastjson.JSONObject;
import com.crm.tcc.entity.TransactionMessage;
import com.crm.tcc.service.TransactionMessageService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.concurrent.TimeUnit;

/**
 * 事务消息服务功能测试
 * 验证半消息发送、确认、消费全流程是否正常
 * 注意：运行测试需本地已启动MySQL与Redis，且已执行schema.sql初始化数据库
 */
@SpringBootTest
public class TccMessageTest {

    @Autowired
    private TransactionMessageService messageService;

    /**
     * 测试完整消息流转流程
     * 发送半消息 → 确认消息 → 等待消费
     *
     * @throws InterruptedException 中断异常
     */
    @Test
    public void testMessageFlow() throws InterruptedException {
        // 构建测试消息
        TransactionMessage message = new TransactionMessage();
        message.setTopic("crm_order");
        message.setBizType("ORDER_CREATE");
        message.setBizId("ORDER_20240520001");
        JSONObject body = new JSONObject();
        body.put("orderId", "ORDER_20240520001");
        body.put("userId", "USER_1001");
        body.put("amount", 999);
        message.setMessageBody(body.toJSONString());

        // 1. 发送半消息
        TransactionMessage halfMessage = messageService.sendHalfMessage(message);
        System.out.println("半消息发送成功，messageId：" + halfMessage.getMessageId());
        System.out.println("消息状态：" + halfMessage.getStatus());

        // 2. 确认消息
        boolean confirmResult = messageService.confirmMessage(halfMessage.getMessageId());
        System.out.println("消息确认结果：" + confirmResult);

        // 等待异步投递与消费
        TimeUnit.SECONDS.sleep(3);

        // 3. 查询最终状态
        TransactionMessage finalMessage = messageService.getByMessageId(halfMessage.getMessageId());
        System.out.println("最终消息状态：" + finalMessage.getStatus());
        System.out.println("消息重试次数：" + finalMessage.getRetryCount());
    }

    /**
     * 测试消息取消流程
     */
    @Test
    public void testMessageCancel() {
        TransactionMessage message = new TransactionMessage();
        message.setTopic("crm_customer");
        message.setBizType("CUSTOMER_DELETE");
        message.setBizId("CUST_2001");
        message.setMessageBody("{\"customerId\":\"CUST_2001\"}");

        TransactionMessage halfMessage = messageService.sendHalfMessage(message);
        System.out.println("半消息发送成功，messageId：" + halfMessage.getMessageId());

        // 取消消息
        boolean cancelResult = messageService.cancelMessage(halfMessage.getMessageId());
        System.out.println("消息取消结果：" + cancelResult);

        TransactionMessage finalMessage = messageService.getByMessageId(halfMessage.getMessageId());
        System.out.println("最终消息状态：" + finalMessage.getStatus());
    }
}
