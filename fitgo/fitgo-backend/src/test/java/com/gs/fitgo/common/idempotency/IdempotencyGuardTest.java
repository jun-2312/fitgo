package com.gs.fitgo.common.idempotency;

import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * P0 幂等真正重放：首次 SETNX 占位并执行；成功写入首次结果快照（TTL 10 分钟）；
 * 重复键命中已完成快照时原样回放并带 replayed=true，首个请求仍在处理中才返回 40905。
 */
class IdempotencyGuardTest {

    @SuppressWarnings("unchecked")
    private static ValueOperations<String, String> ops(StringRedisTemplate redis) {
        ValueOperations<String, String> v = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(v);
        return v;
    }

    @Test
    void 首次提交放行并允许写入结果快照() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        ValueOperations<String, String> v = ops(redis);
        when(v.setIfAbsent(eq("fitgo:idem:k1"), eq("1"), any(Duration.class))).thenReturn(true);
        IdempotencyGuard g = new IdempotencyGuard(redis, "fitgo:idem:");

        assertNull(g.begin("k1"), "首次请求应返回 null 表示继续执行");

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("sessionId", 9001L);
        out.put("volumeKg", 1120.0);
        out.put("replayed", false);
        g.complete("k1", out);

        verify(v).setIfAbsent(eq("fitgo:idem:k1"), eq("1"), eq(Duration.ofMinutes(10)));
        verify(v).set(eq("fitgo:idem:k1"), argThat(s -> s.contains("9001") && s.contains("1120.0")
                && !s.contains("replayed")), eq(Duration.ofMinutes(10)));
    }

    @Test
    void 重复提交命中已缓存结果时原样回放并标记replayed() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        ValueOperations<String, String> v = ops(redis);
        when(v.setIfAbsent(eq("fitgo:idem:k2"), eq("1"), any(Duration.class))).thenReturn(false);
        when(v.get("fitgo:idem:k2")).thenReturn("{\"sessionId\":9001,\"volumeKg\":1120.0,\"executionRate\":100.0}");
        IdempotencyGuard g = new IdempotencyGuard(redis, "fitgo:idem:");

        IdempotencyGuard.Replay replay = g.begin("k2");
        assertNotNull(replay);
        Map<String, Object> body = replay.body();
        assertEquals(9001, ((Number) body.get("sessionId")).intValue());
        assertEquals(1120.0, ((Number) body.get("volumeKg")).doubleValue(), 0.001);
        assertEquals(100.0, ((Number) body.get("executionRate")).doubleValue(), 0.001);
        assertEquals(Boolean.TRUE, body.get("replayed"));
    }

    @Test
    void 首个请求仍在处理中时应报40905等待重试() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        ValueOperations<String, String> v = ops(redis);
        when(v.setIfAbsent(eq("fitgo:idem:k3"), eq("1"), any(Duration.class))).thenReturn(false);
        when(v.get("fitgo:idem:k3")).thenReturn("1");
        IdempotencyGuard g = new IdempotencyGuard(redis, "fitgo:idem:");

        BizException e = assertThrows(BizException.class, () -> g.begin("k3"));
        assertEquals(ErrorCode.STATE_CONFLICT, e.getErrorCode());
        assertTrue(e.getMessage().contains("正在处理中"));
    }

    @Test
    void 首个请求失败后释放键允许重提() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        IdempotencyGuard g = new IdempotencyGuard(redis, "fitgo:idem:");
        g.release("k4");
        verify(redis).delete("fitgo:idem:k4");
    }
}
