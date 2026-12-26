package com.crm.tcc.task;

import com.crm.tcc.common.constant.MessageConstant;
import com.crm.tcc.entity.TransactionMessage;
import com.crm.tcc.mapper.TransactionMessageMapper;
import com.crm.tcc.service.TransactionMessageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 事务回查定时任务
 * 定时扫描超时未确认的消息，主动回调业务方查询事务状态
 * 解决业务方确认接口调用失败、网络异常等导致消息长期挂起的问题
 * 每1分钟执行一次，平衡时效性与系统压力
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MessageConfirmCheckTask {

    private final TransactionMessageMapper messageMapper;
    private final TransactionMessageService messageService;

    @Value("${tcc-message.confirm-timeout}")
    private int confirmTimeout;

    /**
     * 定时执行事务回查
     * 每分钟执行一次，分页批量处理超时消息
     * 避免单次处理数据量过大导致数据库与业务系统压力过高
     */
    @Scheduled(fixedDelay = 60000)
    public void execute() {
        log.debug("开始执行事务消息回查任务");
        LocalDateTime timeoutTime = LocalDateTime.now().minusSeconds(confirmTimeout);
        int pageSize = MessageConstant.TASK_PAGE_SIZE;
        while (true) {
            List<TransactionMessage> timeoutMessages = messageMapper.selectTimeoutPendingMessages(timeoutTime, pageSize);
            if (timeoutMessages == null || timeoutMessages.isEmpty()) {
                break;
            }
            for (TransactionMessage message : timeoutMessages) {
                try {
                    messageService.handleTransactionCheck(message);
                } catch (Exception e) {
                    log.error("事务回查处理异常，messageId：{}", message.getMessageId(), e);
                }
            }
            // 本批数量不足一页，说明已处理完所有数据
            if (timeoutMessages.size() < pageSize) {
                break;
            }
        }
        log.debug("事务消息回查任务执行完成");
    }
}
