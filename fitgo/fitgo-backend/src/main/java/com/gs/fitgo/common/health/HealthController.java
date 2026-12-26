package com.gs.fitgo.common.health;

import com.gs.fitgo.common.api.ApiResponse;
import com.gs.fitgo.common.web.RequestMetrics;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.sql.DataSource;
import java.lang.management.ManagementFactory;
import java.sql.Connection;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 健康检查：docker-compose healthcheck 与「空接口可通」验收点。
 * 除静态信息外，实时探测 MySQL 与 Redis 连通性，并返回进程运行时长、内存与请求指标（轻量可观测性）。
 * 任何一个依赖不可用时 status=DEGRADED（仍返回 200，避免容器被误杀导致无法查日志；监控按 status 字段告警）。
 */
@Tag(name = "00 健康检查")
@RestController
@RequestMapping("/api/v1")
public class HealthController {
    private final DataSource dataSource;
    private final StringRedisTemplate redis;
    private final RequestMetrics metrics;

    public HealthController(DataSource dataSource, StringRedisTemplate redis, RequestMetrics metrics) {
        this.dataSource = dataSource;
        this.redis = redis;
        this.metrics = metrics;
    }

    @Operation(summary = "健康检查（含 DB / Redis 探测、JVM 与请求指标）")
    @GetMapping("/health")
    public ApiResponse<Map<String, Object>> health() {
        Probe db = probeDb();
        Probe rd = probeRedis();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("status", db.up && rd.up ? "UP" : "DEGRADED");
        out.put("service", "fitgo-backend");
        out.put("stage", "batch-1-coding");
        out.put("architecture", "modular-monolith");
        out.put("modules", "M-01..M-09");
        out.put("tables", "DT-01..DT-14");
        out.put("apis", "API-01..API-30");
        out.put("db", probeMap(db));
        out.put("redis", probeMap(rd));
        out.put("uptimeSeconds", ManagementFactory.getRuntimeMXBean().getUptime() / 1000);
        Runtime rt = Runtime.getRuntime();
        out.put("memoryUsedMb", (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024));
        out.put("requests", metrics.snapshot());
        return ApiResponse.ok(out);
    }

    private Probe probeDb() {
        long start = System.nanoTime();
        try (Connection c = dataSource.getConnection()) {
            boolean ok = c.isValid(2);
            return new Probe(ok, (System.nanoTime() - start) / 1_000_000, ok ? null : "invalid connection");
        } catch (Exception e) {
            return new Probe(false, (System.nanoTime() - start) / 1_000_000, rootMessage(e));
        }
    }

    private Probe probeRedis() {
        long start = System.nanoTime();
        try (RedisConnection c = redis.getConnectionFactory().getConnection()) {
            String pong = c.ping();
            boolean ok = "PONG".equalsIgnoreCase(pong);
            return new Probe(ok, (System.nanoTime() - start) / 1_000_000, ok ? null : "unexpected reply: " + pong);
        } catch (Exception e) {
            return new Probe(false, (System.nanoTime() - start) / 1_000_000, rootMessage(e));
        }
    }

    private static Map<String, Object> probeMap(Probe p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("status", p.up ? "UP" : "DOWN");
        m.put("latencyMs", p.latencyMs);
        if (p.error != null) m.put("error", p.error);
        return m;
    }

    private static String rootMessage(Throwable e) {
        Throwable t = e;
        while (t.getCause() != null && t.getCause() != t) t = t.getCause();
        String msg = t.getMessage();
        return msg == null ? t.getClass().getSimpleName() : msg.length() > 160 ? msg.substring(0, 160) : msg;
    }

    private static final class Probe {
        final boolean up;
        final long latencyMs;
        final String error;

        Probe(boolean up, long latencyMs, String error) {
            this.up = up;
            this.latencyMs = latencyMs;
            this.error = error;
        }
    }
}
