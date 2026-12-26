package com.crm.tcc.controller;

import com.crm.tcc.common.result.ApiResult;
import com.crm.tcc.entity.TransactionMessage;
import com.crm.tcc.service.TransactionMessageService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 事务消息HTTP接口
 * 提供接口直接调用的接入方式，供业务系统通过HTTP协议接入
 * 涵盖消息发送、确认、取消、消费确认等核心接口
 */
@RestController
@RequestMapping("/api/message")
@RequiredArgsConstructor
public class TransactionMessageController {

    private final TransactionMessageService messageService;

    /**
     * 发送半消息接口（Try阶段）
     * 业务方执行本地事务前调用，持久化半消息
     *
     * @param message 消息信息
     * @return 消息ID
     */
    @PostMapping("/half")
    public ApiResult<String> sendHalfMessage(@RequestBody TransactionMessage message) {
        TransactionMessage result = messageService.sendHalfMessage(message);
        return ApiResult.success(result.getMessageId());
    }

    /**
     * 确认消息接口（Confirm阶段）
     * 业务方本地事务提交成功后调用，确认消息可投递
     *
     * @param messageId 消息ID
     * @return 操作结果
     */
    @PostMapping("/confirm")
    public ApiResult<Boolean> confirmMessage(@RequestParam String messageId) {
        boolean result = messageService.confirmMessage(messageId);
        return ApiResult.success(result);
    }

    /**
     * 取消消息接口（Cancel阶段）
     * 业务方本地事务回滚时调用，取消消息投递
     *
     * @param messageId 消息ID
     * @return 操作结果
     */
    @PostMapping("/cancel")
    public ApiResult<Boolean> cancelMessage(@RequestParam String messageId) {
        boolean result = messageService.cancelMessage(messageId);
        return ApiResult.success(result);
    }

    /**
     * 消费确认接口
     * 消费端处理完成后调用，标记消息已消费
     *
     * @param messageId 消息ID
     * @return 操作结果
     */
    @PostMapping("/consume/confirm")
    public ApiResult<Boolean> confirmConsume(@RequestParam String messageId) {
        boolean result = messageService.confirmConsume(messageId);
        return ApiResult.success(result);
    }

    /**
     * 消费失败上报接口
     * 消费端处理失败时调用，标记消息等待重试
     *
     * @param messageId  消息ID
     * @param failReason 失败原因
     * @return 操作结果
     */
    @PostMapping("/consume/fail")
    public ApiResult<Boolean> markConsumeFailed(@RequestParam String messageId, @RequestParam String failReason) {
        boolean result = messageService.markConsumeFailed(messageId, failReason);
        return ApiResult.success(result);
    }

    /**
     * 查询消息详情接口
     * 根据消息ID查询消息状态与详情
     *
     * @param messageId 消息ID
     * @return 消息详情
     */
    @GetMapping("/detail")
    public ApiResult<TransactionMessage> getMessageDetail(@RequestParam String messageId) {
        TransactionMessage message = messageService.getByMessageId(messageId);
        return ApiResult.success(message);
    }
}
