package com.gs.fitgo.common.job;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.UUID;

/**
 * 基于 Redis 的轻量任务锁（替代引入 ShedLock 依赖）：
 * SET NX PX 抢锁，value 存实例令牌，释放时先比对令牌再删除，避免误删其他实例后来抢到的锁。
 * Redis 不可用时 tryLock 抛异常，由切面记录日志并跳过本轮（宁可不执行也不并发重复执行）。
 */
@Component
public class JobLock {
    private static final Logger log = LoggerFactory.getLogger(JobLock.class);
    private static final String PREFIX = "fitgo:job:lock:";

    private final StringRedisTemplate redis;
    /** 进程级唯一令牌：同一实例多线程也互不误删。 */
    private final String token = UUID.randomUUID().toString();

    public JobLock(StringRedisTemplate redis) {
        this.redis = redis;
    }

    /** 抢锁成功返回 true；已被其他实例持有时返回 false。 */
    public boolean tryLock(String name, Duration ttl) {
        try {
            Boolean ok = redis.opsForValue().setIfAbsent(PREFIX + name, token, ttl);
            return Boolean.TRUE.equals(ok);
        } catch (RuntimeException e) {
            log.warn("任务锁获取失败 name={}，本轮跳过：{}", name, e.getMessage());
            return false;
        }
    }

    /** 只释放自己持有的锁；网络异常时吞掉，锁会随 TTL 自动过期。 */
    public void unlock(String name) {
        String key = PREFIX + name;
        try {
            if (token.equals(redis.opsForValue().get(key))) {
                redis.delete(key);
            }
        } catch (RuntimeException e) {
            log.warn("任务锁释放失败 name={}（等待 TTL 自动过期）：{}", name, e.getMessage());
        }
    }
}
