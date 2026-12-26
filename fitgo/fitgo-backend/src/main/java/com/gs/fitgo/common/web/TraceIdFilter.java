package com.gs.fitgo.common.web;

import com.gs.fitgo.common.util.TraceIdUtil;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;

/**
 * X-Trace-Id 全链路透传：Nginx → Axios → MDC → ApiResponse / 审计日志。
 * 同时承担轻量可观测性：记录每个请求的耗时与状态到 RequestMetrics，慢请求（≥800ms）打 WARN 日志（带 traceId）。
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TraceIdFilter extends OncePerRequestFilter {
    private static final Logger log = LoggerFactory.getLogger(TraceIdFilter.class);
    private static final long SLOW_MS = 800;
    private final RequestMetrics metrics;

    public TraceIdFilter(RequestMetrics metrics) {
        this.metrics = metrics;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse resp, FilterChain chain)
            throws ServletException, IOException {
        String id = req.getHeader("X-Trace-Id");
        if (id == null || id.isBlank() || id.length() > 64) {
            id = java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 24);
        }
        MDC.put(TraceIdUtil.KEY, id);
        resp.setHeader("X-Trace-Id", id);
        long start = System.nanoTime();
        int status = 500;
        try {
            chain.doFilter(req, resp);
            status = resp.getStatus();
        } finally {
            long costMs = (System.nanoTime() - start) / 1_000_000;
            status = resp.getStatus() > 0 ? resp.getStatus() : status;
            try {
                metrics.record(costMs, status);
            } catch (RuntimeException ignored) {
                // 指标失败不影响请求返回
            }
            if (costMs >= SLOW_MS) {
                log.warn("慢请求 {} {} → {}（{} ms）", req.getMethod(), req.getRequestURI(), status, costMs);
            }
            MDC.clear();
        }
    }
}
