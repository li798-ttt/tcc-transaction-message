package com.crm.tcc.common.exception;

import com.crm.tcc.common.enums.ResultCode;
import lombok.Getter;

/**
 * 业务异常类
 * 用于封装业务逻辑中的可预期异常，由全局异常处理器统一捕获返回
 * 区别于系统异常，业务异常属于正常业务流程中的错误分支
 */
@Getter
public class BusinessException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * 错误码
     */
    private final Integer code;

    /**
     * 通过错误码枚举构造业务异常
     *
     * @param resultCode 错误码枚举
     */
    public BusinessException(ResultCode resultCode) {
        super(resultCode.getMessage());
        this.code = resultCode.getCode();
    }

    /**
     * 自定义错误信息构造业务异常
     *
     * @param code    错误码
     * @param message 错误信息
     */
    public BusinessException(Integer code, String message) {
        super(message);
        this.code = code;
    }
}
