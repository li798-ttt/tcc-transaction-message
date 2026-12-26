package com.crm.tcc.aop;

import java.lang.annotation.*;

/**
 * 事务消息注解
 * 用于注解式接入事务消息，标注于业务方法上
 * 方法执行前自动发送半消息，方法正常返回后自动确认消息
 * 方法抛出异常时自动取消消息，实现业务代码无侵入
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface TransactionalMessage {

    /**
     * 消息主题，必填
     * 对应消息队列主题，消费端按主题订阅
     */
    String topic();

    /**
     * 业务类型，用于事务回查路由
     */
    String bizType();

    /**
     * 业务ID表达式，支持Spring EL
     * 从方法参数中提取业务ID，如 #order.id
     * 为空则默认使用方法参数哈希生成
     */
    String bizIdExpression() default "";

    /**
     * 消息体表达式，支持Spring EL
     * 从方法参数中提取消息体内容，默认序列化方法返回值
     */
    String bodyExpression() default "";
}
