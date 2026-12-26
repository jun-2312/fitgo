package com.gs.fitgo.common.util;

import org.slf4j.MDC;
import java.util.UUID;

/** X-Trace-Id 全链路透传：Nginx → Axios 拦截器 → MDC → ApiResponse / 审计日志。 */
public final class TraceIdUtil {
    public static final String KEY = "traceId";

    private TraceIdUtil() {}

    public static String current() {
        String id = MDC.get(KEY);
        if (id == null || id.isBlank()) {
            id = UUID.randomUUID().toString().replace("-", "").substring(0, 24);
            MDC.put(KEY, id);
        }
        return id;
    }
}
