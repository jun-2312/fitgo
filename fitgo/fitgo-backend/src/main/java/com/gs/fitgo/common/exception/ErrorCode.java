package com.gs.fitgo.common.exception;

/**
 * 全局错误码枚举（概要设计 3.6）。前后端共用一份：frontend/src/types/errorCode.ts 与之逐项对应。
 * 分段：40 认证与权限 / 409 状态与授权冲突 / 422 参数校验 / 429 限流 / 500 内部错误。
 */
public enum ErrorCode {
    OK(20000, "成功"),
    UNAUTHORIZED(40101, "未登录"),
    TOKEN_EXPIRED(40102, "令牌过期"),
    TOKEN_REVOKED(40103, "令牌已吊销"),
    FORBIDDEN_ROLE(40302, "当前账号无权访问该页面"),
    RELATION_INVALID(40303, "指导关系已结束，无法查看该学员数据"),
    GRANT_REQUIRED(40901, "该数据项未获授权或授权已失效"),
    COACH_CAPACITY_FULL(40902, "该教练当前服务名额已满"),
    STATE_CONFLICT(40905, "状态冲突，请刷新后重试"),
    PARAM_INVALID(42201, "参数校验失败"),
    RATE_LIMITED(42901, "请求过于频繁"),
    INTERNAL_ERROR(50000, "内部错误");

    private final int code;
    private final String message;

    ErrorCode(int code, String message) {
        this.code = code;
        this.message = message;
    }

    public int getCode() { return code; }
    public String getMessage() { return message; }

    public static ErrorCode of(int code) {
        for (ErrorCode e : values()) {
            if (e.code == code) return e;
        }
        return INTERNAL_ERROR;
    }
}
