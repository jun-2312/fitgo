package com.gs.fitgo.integration;

import com.gs.fitgo.common.api.dto.NotifyPageView;
import com.gs.fitgo.common.idempotency.IdempotencyGuard;
import com.gs.fitgo.common.job.JobLock;
import com.gs.fitgo.common.notify.NotifyService;
import com.gs.fitgo.common.util.SnowflakeId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 真实 MySQL + Redis 集成测试（本机没有依赖时由 InfraAvailableCondition 自动跳过）：
 * 覆盖数据库迁移自动执行、站内消息游标分页/已读/清理、任务锁互斥、幂等结果回放。
 * 这些路径依赖真实唯一索引、事务与 Redis 语义，纯 Mockito 单测覆盖不到。
 */
@ExtendWith(InfraAvailableCondition.class)
@SpringBootTest
class CoreIntegrationTest {

    @Autowired NotifyService notify;
    @Autowired JdbcTemplate jdbc;
    @Autowired JobLock jobLock;
    @Autowired StringRedisTemplate redis;
    @Autowired IdempotencyGuard idem;

    @Test
    void 启动时自动应用V1与V2迁移脚本并留有记录() {
        Integer tables = jdbc.queryForObject(
                "SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_schema_migration'",
                Integer.class);
        assertEquals(1, tables);
        Integer v1 = jdbc.queryForObject("SELECT COUNT(*) FROM t_schema_migration WHERE version = 'V1'", Integer.class);
        Integer v2 = jdbc.queryForObject("SELECT COUNT(*) FROM t_schema_migration WHERE version = 'V2'", Integer.class);
        assertEquals(1, v1);
        assertEquals(1, v2);
        Integer coaches = jdbc.queryForObject("SELECT COUNT(*) FROM t_coach WHERE coach_id IN (1001, 1002)", Integer.class);
        assertEquals(2, coaches);
    }

    @Test
    void 站内消息真实分页_已读与保留期清理() {
        Long uid = SnowflakeId.next();
        LocalDateTime now = LocalDateTime.now();
        try {
            for (int i = 0; i < 5; i++) {
                notify.pushTo(uid, "PLAN_DISPATCH", "集成测试消息 " + i);
            }
            NotifyPageView p1 = notify.page(uid, null, 2);
            assertEquals(2, p1.getItems().size());
            assertTrue(p1.isHasMore());
            assertEquals(5, p1.getUnread());
            assertNotNull(p1.getNextBeforeId());

            NotifyPageView p2 = notify.page(uid, Long.parseLong(p1.getNextBeforeId()), 2);
            assertEquals(2, p2.getItems().size());
            assertTrue(p2.isHasMore());

            NotifyPageView p3 = notify.page(uid, Long.parseLong(p2.getNextBeforeId()), 2);
            assertEquals(1, p3.getItems().size());
            assertFalse(p3.isHasMore());
            // 三页合起来不重复、不遗漏
            java.util.Set<String> ids = new java.util.HashSet<>();
            for (NotifyPageView p : java.util.List.of(p1, p2, p3)) for (var it : p.getItems()) ids.add(it.getId());
            assertEquals(5, ids.size());

            notify.markRead(uid, null, true);
            assertEquals(0, notify.unreadCount(uid));

            int purged = notify.purgeOlderThan(now.plusSeconds(5));
            assertTrue(purged >= 5);
            assertEquals(0, notify.page(uid, null, 20).getItems().size());
        } finally {
            jdbc.update("DELETE FROM t_notification WHERE user_id = ?", uid);
        }
    }

    @Test
    void 任务锁在真实Redis下跨实例互斥且释放后可再次获取() {
        String name = "it-" + UUID.randomUUID();
        JobLock otherInstance = new JobLock(redis);
        assertTrue(jobLock.tryLock(name, Duration.ofSeconds(20)));
        assertFalse(otherInstance.tryLock(name, Duration.ofSeconds(20)), "另一实例抢同一把锁必须失败");
        jobLock.unlock(name);
        assertTrue(otherInstance.tryLock(name, Duration.ofSeconds(20)));
        otherInstance.unlock(name);
    }

    @Test
    void 幂等键在真实Redis下回放首次结果且不重复执行业务() {
        String key = "it-idem-" + UUID.randomUUID();
        assertNull(idem.begin(key), "首次请求应占位成功");
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("sessionId", "1001");
        payload.put("volumeKg", 1250.5);
        idem.complete(key, payload);

        IdempotencyGuard.Replay replay = idem.begin(key);
        assertNotNull(replay);
        assertEquals(true, replay.body().get("replayed"));
        assertEquals("1001", replay.body().get("sessionId"));
        assertEquals(1250.5, ((Number) replay.body().get("volumeKg")).doubleValue(), 0.001);
        idem.release(key);
    }
}
