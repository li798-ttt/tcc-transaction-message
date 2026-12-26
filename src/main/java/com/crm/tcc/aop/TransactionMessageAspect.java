package com.crm.tcc.aop;

import com.alibaba.fastjson.JSON;
import com.crm.tcc.entity.TransactionMessage;
import com.crm.tcc.service.TransactionMessageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.core.DefaultParameterNameDiscoverer;
import org.springframework.expression.EvaluationContext;
import org.springframework.expression.Expression;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.StandardEvaluationContext;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * 事务消息AOP切面
 * 拦截标注@TransactionalMessage的方法，实现自动化TCC事务消息流程
 * 流程：发送半消息 → 执行目标方法 → 成功则确认消息，异常则取消消息
 * 支持Spring EL表达式提取业务参数，灵活适配不同业务方法
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class TransactionMessageAspect {

    private final TransactionMessageService messageService;

    /**
     * SpEL表达式解析器
     */
    private final SpelExpressionParser parser = new SpelExpressionParser();

    /**
     * 参数名发现器，用于获取方法参数名称
     */
    private final DefaultParameterNameDiscoverer parameterNameDiscoverer = new DefaultParameterNameDiscoverer();

    /**
     * 环绕通知，拦截注解方法
     *
     * @param joinPoint  连接点
     * @param annotation 注解实例
     * @return 方法执行结果
     * @throws Throwable 方法执行异常
     */
    @Around("@annotation(annotation)")
    public Object around(ProceedingJoinPoint joinPoint, TransactionalMessage annotation) throws Throwable {
        // 生成消息ID
        String messageId = UUID.randomUUID().toString().replace("-", "");
        // 解析方法参数，构建EL上下文
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Object[] args = joinPoint.getArgs();
        String[] paramNames = parameterNameDiscoverer.getParameterNames(signature.getMethod());
        EvaluationContext context = new StandardEvaluationContext();
        if (paramNames != null) {
            for (int i = 0; i < paramNames.length; i++) {
                context.setVariable(paramNames[i], args[i]);
            }
        }
        // 解析业务ID
        String bizId = resolveExpression(annotation.bizIdExpression(), context, messageId);
        // 构建半消息
        TransactionMessage message = new TransactionMessage();
        message.setMessageId(messageId);
        message.setTopic(annotation.topic());
        message.setBizType(annotation.bizType());
        message.setBizId(bizId);
        // 消息体暂存占位，方法执行后填充
        message.setMessageBody("");
        // Try阶段：发送半消息
        messageService.sendHalfMessage(message);
        log.debug("注解方式发送半消息成功，messageId：{}", messageId);
        Object result;
        try {
            // 执行业务方法
            result = joinPoint.proceed();
            // 方法执行成功，填充消息体
            String messageBody = resolveExpression(annotation.bodyExpression(), context, result != null ? JSON.toJSONString(result) : "");
            message.setMessageBody(messageBody);
            // Confirm阶段：确认消息
            messageService.confirmMessage(messageId);
            log.debug("注解方式确认消息成功，messageId：{}", messageId);
        } catch (Throwable e) {
            // 方法执行异常，Cancel阶段：取消消息
            log.warn("业务方法执行异常，取消事务消息，messageId：{}", messageId, e);
            messageService.cancelMessage(messageId);
            throw e;
        }
        return result;
    }

    /**
     * 解析SpEL表达式
     * 表达式为空则返回默认值
     *
     * @param expressionStr 表达式字符串
     * @param context       求值上下文
     * @param defaultValue  默认值
     * @return 解析结果
     */
    private String resolveExpression(String expressionStr, EvaluationContext context, String defaultValue) {
        if (expressionStr == null || expressionStr.trim().length() == 0) {
            return defaultValue;
        }
        try {
            Expression expression = parser.parseExpression(expressionStr);
            Object value = expression.getValue(context);
            return value != null ? value.toString() : defaultValue;
        } catch (Exception e) {
            log.warn("SpEL表达式解析失败，表达式：{}", expressionStr, e);
            return defaultValue;
        }
    }
}
