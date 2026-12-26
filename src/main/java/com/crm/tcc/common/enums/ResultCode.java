package com.crm.tcc.common.enums;

import lombok.Getter;

/**
 * 接口响应码枚举
 * 统一定义全局错误码，便于前端与调用方异常识别与处理
 * 遵循通用编码规范，200为成功，业务异常以4xxx开头，系统异常以5xxx开头
 */
@Getter
public enum ResultCode {

    /**
     * 请求成功
     */
    SUCCESS(200, "操作成功"),

    /**
     * 参数校验失败
     */
    PARAM_ERROR(4000, "参数不合法"),

    /**
     * 消息不存在
     */
    MESSAGE_NOT_EXIST(4001, "事务消息不存在"),

    /**
     * 消息状态异常，不允许当前操作
     */
    MESSAGE_STATUS_ERROR(4002, "消息状态异常，无法执行当前操作"),

    /**
     * 消息重复发送
     */
    MESSAGE_DUPLICATE(4003, "消息ID重复，请勿重复发送"),

    /**
     * 业务系统异常
     */
    BUSINESS_ERROR(4004, "业务处理异常"),

    /**
     * 系统内部错误
     */
    SYSTEM_ERROR(5000, "系统内部异常");

    private final Integer code;
    private final String message;

    ResultCode(Integer code, String message) {
        this.code = code;
        this.message = message;
    }
}
