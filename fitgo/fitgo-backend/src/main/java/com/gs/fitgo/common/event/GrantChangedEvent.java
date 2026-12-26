package com.gs.fitgo.common.event;

import com.gs.fitgo.common.annotation.GrantType;

/** 授权变更事件：开启／撤销后发布，触发清缓存、审计与教练端同步（撤销 ≤1 s 生效）。 */
public class GrantChangedEvent extends DomainEvent {
    private final Long relationId;
    private final GrantType grantType;
    private final boolean granted;

    public GrantChangedEvent(Long relationId, GrantType grantType, boolean granted) {
        this.relationId = relationId;
        this.grantType = grantType;
        this.granted = granted;
    }

    public Long getRelationId() { return relationId; }
    public GrantType getGrantType() { return grantType; }
    public boolean isGranted() { return granted; }
}
