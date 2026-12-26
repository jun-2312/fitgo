package com.gs.fitgo.common.web;

import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 轻量进程内请求指标（无额外依赖）：总请求数、5xx 错误数、慢请求数（≥800ms）与累计耗时。
 * 由 TraceIdFilter 记录、健康检查接口输出，方便联调与答辩演示「可观测性」。
 */
@Component
public class RequestMetrics {
    private final AtomicLong total = new AtomicLong();
    private final AtomicLong errors = new AtomicLong();
    private final AtomicLong slow = new AtomicLong();
    private final AtomicLong totalMillis = new AtomicLong();

    public void record(long millis, int status) {
        total.incrementAndGet();
        totalMillis.addAndGet(Math.max(0, millis));
        if (status >= 500) errors.incrementAndGet();
        if (millis >= 800) slow.incrementAndGet();
    }

    public Map<String, Object> snapshot() {
        long t = total.get();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("total", t);
        m.put("errors5xx", errors.get());
        m.put("slow", slow.get());
        m.put("avgMs", t == 0 ? 0 : Math.round((double) totalMillis.get() / t));
        return m;
    }
}
