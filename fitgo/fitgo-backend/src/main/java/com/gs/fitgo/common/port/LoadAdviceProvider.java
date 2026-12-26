package com.gs.fitgo.common.port;

import com.gs.fitgo.common.api.dto.PlanAdviceDTO;

/**
 * 负荷建议端口（依赖倒置）：接口定义在 M-09，实现在 M-05（checkin）。
 * 计划建议（M-02 profile）需要联动历史成绩，但按 ArchUnit 单向依赖约束 profile 是 checkin 的上游，
 * 不允许反向依赖；由下游实现本接口并在运行时注入，既打通闭环又不破坏分层。
 */
public interface LoadAdviceProvider {
    /** 把「历史最佳成绩 → 目标重量参考」补进计划建议；无授权或无成绩时只写口径说明。 */
    void enrich(PlanAdviceDTO advice, Long studentId, Long coachId);
}
