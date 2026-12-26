package com.crm.tcc.common.exception;

import com.crm.tcc.common.enums.ResultCode;
import com.crm.tcc.common.result.ApiResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.BindException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 全局异常处理器
 * 统一捕获Controller层抛出的各类异常，转换为标准响应格式返回
 * 避免异常堆栈直接暴露给调用方，同时统一日志记录
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * 捕获自定义业务异常
     * 属于业务预期内异常，按对应错误码返回
     *
     * @param e 业务异常对象
     * @return 标准错误响应
     */
    @ExceptionHandler(BusinessException.class)
    public ApiResult<Void> handleBusinessException(BusinessException e) {
        log.warn("业务异常：{}", e.getMessage());
        return ApiResult.fail(e.getCode(), e.getMessage());
    }

    /**
     * 捕获参数校验异常
     * 提取校验失败信息，返回参数错误响应
     *
     * @param e 参数校验异常
     * @return 标准错误响应
     */
    @ExceptionHandler({MethodArgumentNotValidException.class, BindException.class})
    public ApiResult<Void> handleParamException(Exception e) {
        String errorMsg = "参数校验失败";
        if (e instanceof MethodArgumentNotValidException) {
            MethodArgumentNotValidException ex = (MethodArgumentNotValidException) e;
            if (ex.getBindingResult().getFieldError() != null) {
                errorMsg = ex.getBindingResult().getFieldError().getDefaultMessage();
            }
        } else if (e instanceof BindException) {
            BindException ex = (BindException) e;
            if (ex.getBindingResult().getFieldError() != null) {
                errorMsg = ex.getBindingResult().getFieldError().getDefaultMessage();
            }
        }
        log.warn("参数校验异常：{}", errorMsg);
        return ApiResult.fail(ResultCode.PARAM_ERROR.getCode(), errorMsg);
    }

    /**
     * 捕获其他未预期异常
     * 属于系统异常，记录错误日志，返回通用错误提示
     *
     * @param e 异常对象
     * @return 标准错误响应
     */
    @ExceptionHandler(Exception.class)
    public ApiResult<Void> handleException(Exception e) {
        log.error("系统异常：", e);
        return ApiResult.fail(ResultCode.SYSTEM_ERROR);
    }
}
