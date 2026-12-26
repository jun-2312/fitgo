package com.gs.fitgo.common.event;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 写操作统一在 Application 层开启事务，事务提交后调用 publish 发布事件。 */
@Component
public class DomainEventPublisher {
    private final ApplicationEventPublisher publisher;

    public DomainEventPublisher(ApplicationEventPublisher publisher) {
        this.publisher = publisher;
    }

    @Transactional
    public void publish(DomainEvent event) {
        publisher.publishEvent(event);
    }
}
