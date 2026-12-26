package com.gs.fitgo.common.job;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * 把 {@link DistributedJob} 织入 @Scheduled 方法：抢不到锁说明其他实例正在跑同一任务，直接跳过本轮。
 * 任务抛出的业务异常原样向外抛，由 Spring 调度器记录，不影响锁释放（finally）。
 */
@Aspect
@Component
public class JobLockAspect {
    private static final Logger log = LoggerFactory.getLogger(JobLockAspect.class);
    private final JobLock lock;

    public JobLockAspect(JobLock lock) {
        this.lock = lock;
    }

    @Around("@annotation(distributedJob)")
    public Object around(ProceedingJoinPoint pjp, DistributedJob distributedJob) throws Throwable {
        String name = distributedJob.name();
        if (!lock.tryLock(name, Duration.ofSeconds(distributedJob.ttlSeconds()))) {
            log.info("定时任务 {} 已在其他实例执行，本实例跳过", name);
            return null;
        }
        try {
            return pjp.proceed();
        } finally {
            lock.unlock(name);
        }
    }
}
