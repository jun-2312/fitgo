package com.gs.fitgo.common.port;

/** 关系流转端口：接口在 M-09，实现在 M-03，避免下游模块注入上游 CommandService。 */
public interface RelationFlowPort {
    void enterReview(Long relationId, Long coachId);
    Long renew(Long relationId, Long coachId, Integer nextCycleWeeks);
}
