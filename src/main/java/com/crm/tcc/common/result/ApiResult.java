package com.crm.tcc.common.result;

import com.crm.tcc.common.enums.ResultCode;
import lombok.Data;

import java.io.Serializable;

/**
 * 全局统一响应结果封装
 * 所有HTTP接口均返回该格式，保证接口响应规范统一
 * 提供便捷构造方法，简化成功与失败响应的构建
 *
 * @param <T> 响应数据泛型
 */
@Data
public class ApiResult<T> implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 响应状态码
     */
    private Integer code;

    /**
     * 响应提示信息
     */
    private String message;

    /**
     * 响应业务数据
     */
    private T data;

    /**
     * 成功响应，无返回数据
     *
     * @param <T> 泛型
     * @return 成功响应对象
     */
    public static <T> ApiResult<T> success() {
        ApiResult<T> result = new ApiResult<>();
        result.setCode(ResultCode.SUCCESS.getCode());
        result.setMessage(ResultCode.SUCCESS.getMessage());
        return result;
    }

    /**
     * 成功响应，携带业务数据
     *
     * @param data 返回数据
     * @param <T>  数据泛型
     * @return 成功响应对象
     */
    public static <T> ApiResult<T> success(T data) {
        ApiResult<T> result = new ApiResult<>();
        result.setCode(ResultCode.SUCCESS.getCode());
        result.setMessage(ResultCode.SUCCESS.getMessage());
        result.setData(data);
        return result;
    }

    /**
     * 失败响应，使用指定错误码
     *
     * @param resultCode 错误码枚举
     * @param <T>        泛型
     * @return 失败响应对象
     */
    public static <T> ApiResult<T> fail(ResultCode resultCode) {
        ApiResult<T> result = new ApiResult<>();
        result.setCode(resultCode.getCode());
        result.setMessage(resultCode.getMessage());
        return result;
    }

    /**
     * 失败响应，自定义错误信息
     *
     * @param code    错误码
     * @param message 错误信息
     * @param <T>     泛型
     * @return 失败响应对象
     */
    public static <T> ApiResult<T> fail(Integer code, String message) {
        ApiResult<T> result = new ApiResult<>();
        result.setCode(code);
        result.setMessage(message);
        return result;
    }
}
