package com.gs.fitgo.common.exception;

import com.gs.fitgo.common.api.ApiResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** 统一异常出口：任何异常都输出 {code,message,data,traceId}，日志脱敏。 */
@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(BizException.class)
    public ApiResponse<Void> handleBiz(BizException e) {
        return ApiResponse.fail(e.getErrorCode(), e.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ApiResponse<Void> handleValid(MethodArgumentNotValidException e) {
        return ApiResponse.fail(ErrorCode.PARAM_INVALID);
    }

    /**
     * 唯一键冲突属于「业务上已经存在」，不是系统故障：
     * 直接抛 500 会让用户只看到「内部错误」，也无从知道下一步该做什么。
     */
    @ExceptionHandler(org.springframework.dao.DuplicateKeyException.class)
    public ApiResponse<Void> handleDuplicate(org.springframework.dao.DuplicateKeyException e) {
        log.warn("duplicate key rejected: {}", e.getMostSpecificCause().getMessage());
        return ApiResponse.fail(ErrorCode.STATE_CONFLICT, "该记录已存在，请刷新后重试");
    }

    @ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException.class)
    public ApiResponse<Void> handleUploadSize(org.springframework.web.multipart.MaxUploadSizeExceededException e) {
        return ApiResponse.fail(ErrorCode.PARAM_INVALID, "上传的照片或视频不能超过 10 MB");
    }

    @ExceptionHandler(org.springframework.web.multipart.MultipartException.class)
    public ApiResponse<Void> handleMultipart(org.springframework.web.multipart.MultipartException e) {
        return ApiResponse.fail(ErrorCode.PARAM_INVALID, "上传请求不完整或文件过大，请重新选择");
    }

    @ExceptionHandler(Exception.class)
    public ApiResponse<Void> handleOther(Exception e) {
        log.error("unhandled exception, traceId in response", e);
        return ApiResponse.fail(ErrorCode.INTERNAL_ERROR);
    }
}
