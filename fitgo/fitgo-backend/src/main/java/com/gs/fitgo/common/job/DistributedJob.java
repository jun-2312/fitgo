package com.gs.fitgo.common.job;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 给 @Scheduled 定时任务加分布式互斥：多实例部署时同一时刻只有一个实例真正执行。
 * 由 {@link JobLockAspect} 通过 Redis NX 锁实现；单测直接调用任务方法时不经过代理，仍可按原逻辑验证。
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface DistributedJob {
    /** 锁名称（全局唯一，不含 "'fitgo:job:lock:'" 前缀）。 */
    String name();
    /** 锁 TTL 秒数：实例异常退出时到期自动释放，应大于任务单次最长耗时。 */
    int ttlSeconds() default 300;
}
