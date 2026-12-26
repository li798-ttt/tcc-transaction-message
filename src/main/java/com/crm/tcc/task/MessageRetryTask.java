package com.crm.tcc.task;

import com.crm.tcc.common.constant.MessageConstant;
import com.crm.tcc.common.enums.MessageStatusEnum;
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
 * 消息重试投递定时任务
 * 定时扫描消费失败且达到重试时间的消息，重新投递至队列
 * 采用指数退避重试策略，避免频繁重试加重下游系统压力
 * 每30秒执行一次，保证失败消息能及时重试
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MessageRetryTask {

    private final TransactionMessageMapper messageMapper;
    private final TransactionMessageService messageService;

    @Value("${tcc-message.max-retry-count}")
    private int maxRetryCount;

    /**
     * 定时执行消息重试投递
     * 每30秒执行一次，分页批量处理待重试消息
     */
    @Scheduled(fixedDelay = 30000)
    public void execute() {
        log.debug("开始执行消息重试投递任务");
        LocalDateTime now = LocalDateTime.now();
        int pageSize = MessageConstant.TASK_PAGE_SIZE;
        while (true) {
            List<TransactionMessage> retryMessages = messageMapper.selectRetryMessages(now, maxRetryCount, pageSize);
            if (retryMessages == null || retryMessages.isEmpty()) {
                break;
            }
            for (TransactionMessage message : retryMessages) {
                try {
                    // 重置状态为已确认，重新触发投递
                    message.setStatus(MessageStatusEnum.CONFIRMED.getCode());
                    message.setUpdateTime(LocalDateTime.now());
                    messageMapper.updateById(message);
                    // 异步投递消息
                    messageService.deliverMessage(message);
                    log.info("消息重试投递成功，messageId：{}，重试次数：{}", message.getMessageId(), message.getRetryCount());
                } catch (Exception e) {
                    log.error("消息重试投递异常，messageId：{}", message.getMessageId(), e);
                }
            }
            if (retryMessages.size() < pageSize) {
                break;
            }
        }
        log.debug("消息重试投递任务执行完成");
    }
}
