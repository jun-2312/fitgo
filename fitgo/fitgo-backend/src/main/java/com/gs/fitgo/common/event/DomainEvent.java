package com.gs.fitgo.common.event;

import java.time.Instant;

/** 领域事件基类：事务提交后由 DomainEventPublisher 发布，监听器异步执行通知／快照／同步。 */
public abstract class DomainEvent {
    private final Instant occurredAt = Instant.now();
    public Instant getOccurredAt() { return occurredAt; }
}
