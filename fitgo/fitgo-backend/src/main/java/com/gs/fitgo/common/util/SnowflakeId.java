package com.gs.fitgo.common.util;

import java.util.concurrent.atomic.AtomicLong;

/**
 * 雪花 ID 生成器（所有表主键统一 BIGINT 雪花 ID，不使用数据库自增）。
 * 批次 0 提供本地实现；生产多实例时由 M-09 统一分配 workerId。
 */
public final class SnowflakeId {
    private static final AtomicLong SEQ = new AtomicLong(0);
    private static final long EPOCH = 1735689600000L; // 2025-01-01 UTC
    /** 10 bit workerId：由 FITGO_WORKER_ID 环境变量注入，多实例部署必须各自唯一，默认 1 兼容单节点。 */
    private static final long WORKER = resolveWorkerId();

    private SnowflakeId() {}

    private static long resolveWorkerId() {
        String raw = System.getenv("FITGO_WORKER_ID");
        if (raw == null || raw.isBlank()) return 1L;
        try {
            long id = Long.parseLong(raw.trim());
            return (id & 0x3FFL) == 0 ? 1L : (id & 0x3FFL); // 限 10 bit，0 保留给默认
        } catch (NumberFormatException e) {
            return 1L;
        }
    }

    public static long next() {
        long ts = System.currentTimeMillis() - EPOCH;
        long seq = SEQ.incrementAndGet() & 0xFFF;
        return (ts << 22) | (WORKER << 12) | seq;
    }
}
