package com.gs.fitgo.common.api;

import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.common.util.TraceIdUtil;
import java.io.Serializable;

/** 统一响应 {code, message, data, traceId}（概要设计 5.2），前后端共用错误码枚举。 */
public class ApiResponse<T> implements Serializable {
    private int code;
    private String message;
    private T data;
    private String traceId;

    public ApiResponse() {}

    public ApiResponse(int code, String message, T data) {
        this.code = code;
        this.message = message;
        this.data = data;
        this.traceId = TraceIdUtil.current();
    }

    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(ErrorCode.OK.getCode(), ErrorCode.OK.getMessage(), data);
    }

    public static <T> ApiResponse<T> ok(T data, String message) {
        return new ApiResponse<>(ErrorCode.OK.getCode(), message, data);
    }

    public static <T> ApiResponse<T> fail(ErrorCode ec) {
        return new ApiResponse<>(ec.getCode(), ec.getMessage(), null);
    }

    public static <T> ApiResponse<T> fail(ErrorCode ec, String message) {
        return new ApiResponse<>(ec.getCode(), message, null);
    }

    public int getCode() { return code; }
    public String getMessage() { return message; }
    public T getData() { return data; }
    public String getTraceId() { return traceId; }
    public void setCode(int code) { this.code = code; }
    public void setMessage(String message) { this.message = message; }
    public void setData(T data) { this.data = data; }
    public void setTraceId(String traceId) { this.traceId = traceId; }
}
