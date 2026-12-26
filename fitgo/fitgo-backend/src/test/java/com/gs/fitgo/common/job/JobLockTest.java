package com.gs.fitgo.common.job;

import org.aspectj.lang.ProceedingJoinPoint;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** 定时任务分布式锁：抢锁、仅释放自己的锁、异常安全、切面跳过与异常透传。 */
class JobLockTest {

    private StringRedisTemplate redis;
    private ValueOperations<String, String> ops;
    private JobLock lock;

    @SuppressWarnings("unchecked")
    @BeforeEach
    void setUp() {
        redis = mock(StringRedisTemplate.class);
        ops = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(ops);
        lock = new JobLock(redis);
    }

    @Test
    void 抢锁成功且只删除自己持有的令牌() {
        when(ops.setIfAbsent(eq("fitgo:job:lock:demo"), anyString(), any(Duration.class))).thenReturn(true);
        assertTrue(lock.tryLock("demo", Duration.ofSeconds(60)));

        ArgumentCaptor<String> token = ArgumentCaptor.forClass(String.class);
        verify(ops).setIfAbsent(eq("fitgo:job:lock:demo"), token.capture(), eq(Duration.ofSeconds(60)));

        when(ops.get("fitgo:job:lock:demo")).thenReturn(token.getValue());
        lock.unlock("demo");
        verify(redis).delete("fitgo:job:lock:demo");
    }

    @Test
    void 锁已被其他实例持有时不会误删他人锁() {
        when(ops.get("fitgo:job:lock:demo")).thenReturn("someone-else");
        lock.unlock("demo");
        verify(redis, never()).delete(anyString());
    }

    @Test
    void 抢锁或释放时Redis异常不向外抛() {
        when(ops.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenThrow(new RuntimeException("redis down"));
        assertFalse(lock.tryLock("demo", Duration.ofSeconds(10)), "Redis 不可用时跳过本轮而不是并发执行");

        when(ops.get(anyString())).thenThrow(new RuntimeException("redis down"));
        assertDoesNotThrow(() -> lock.unlock("demo"));
    }

    @Test
    void 切面抢不到锁时跳过任务且不释放锁() throws Throwable {
        JobLock mockLock = mock(JobLock.class);
        JobLockAspect aspect = new JobLockAspect(mockLock);
        when(mockLock.tryLock(eq("demo"), any())).thenReturn(false);
        ProceedingJoinPoint pjp = mock(ProceedingJoinPoint.class);
        DistributedJob ann = mock(DistributedJob.class);
        when(ann.name()).thenReturn("demo");
        when(ann.ttlSeconds()).thenReturn(60);

        assertNull(aspect.around(pjp, ann));
        verify(pjp, never()).proceed();
        verify(mockLock, never()).unlock(anyString());
    }

    @Test
    void 切面任务异常时仍释放锁并原样抛出() throws Throwable {
        JobLock mockLock = mock(JobLock.class);
        JobLockAspect aspect = new JobLockAspect(mockLock);
        when(mockLock.tryLock(eq("demo"), any())).thenReturn(true);
        ProceedingJoinPoint pjp = mock(ProceedingJoinPoint.class);
        when(pjp.proceed()).thenThrow(new IllegalStateException("boom"));
        DistributedJob ann = mock(DistributedJob.class);
        when(ann.name()).thenReturn("demo");
        when(ann.ttlSeconds()).thenReturn(60);

        IllegalStateException e = assertThrows(IllegalStateException.class, () -> aspect.around(pjp, ann));
        assertEquals("boom", e.getMessage());
        verify(mockLock).unlock("demo");
    }
}
