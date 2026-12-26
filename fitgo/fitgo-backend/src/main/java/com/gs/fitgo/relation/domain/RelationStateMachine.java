package com.gs.fitgo.relation.domain;

import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import java.util.Set;

/**
 * 关系状态机（M-03 枢纽，C1 判定落点）。
 * T-01 RS_01→RS_02 学员申请 / T-02 RS_01→RS_02 教练邀请 / T-03 RS_02→RS_03 双向确认
 * T-04 RS_03→RS_04 授权达成开始服务 / T-05 RS_04→RS_05 暂停 / T-06 RS_05→RS_04 恢复
 * T-07 RS_04→RS_06 周期复盘 / T-08 RS_06→RS_04 续约 / T-09 RS_06→RS_07 结束
 * T-10 RS_04/RS_05/RS_06→RS_07 解绑（T-04/06/07/10 必须写不可篡改审计日志）。
 * T-11 RS_03→RS_07 已双向确认但未进入服务即解绑（需求分析书未覆盖的空档，补充约定：
 *      确认后双方仍可放弃绑定，否则该状态既不能授权达成也不能解绑，形成死锁）。
 */
public final class RelationStateMachine {
    private static final Set<String> ALLOWED = Set.of(
            "RS_01>RS_02", "RS_02>RS_03", "RS_03>RS_04", "RS_04>RS_05", "RS_05>RS_04",
            "RS_04>RS_06", "RS_06>RS_04", "RS_06>RS_07", "RS_04>RS_07", "RS_05>RS_07",
            "RS_02>RS_07", "RS_03>RS_07");
    private static final Set<String> AUDITED = Set.of(
            "RS_03>RS_04", "RS_05>RS_04", "RS_04>RS_06", "RS_04>RS_07", "RS_05>RS_07", "RS_06>RS_07");

    private RelationStateMachine() {}

    /** C1：服务中 RS_04 或周期复盘 RS_06 视为指导可进行；失败码 40303。 */
    public static boolean isServing(RelationStatus status) {
        return status == RelationStatus.RS_04 || status == RelationStatus.RS_06;
    }

    public static boolean isServing(String status) {
        return "RS_04".equals(status) || "RS_06".equals(status);
    }

    public static void requireServing(RelationStatus status) {
        if (!isServing(status)) throw new BizException(ErrorCode.RELATION_INVALID);
    }

    public static boolean canTransit(RelationStatus from, RelationStatus to) {
        return from != null && to != null && from != to && ALLOWED.contains(from.name() + ">" + to.name());
    }

    public static boolean canTransit(String from, String to) {
        return from != null && to != null && !from.equals(to) && ALLOWED.contains(from + ">" + to);
    }

    /** 非法迁移返回 40905 状态冲突，请刷新后重试。 */
    public static void requireTransit(String from, String to) {
        if (!canTransit(from, to)) throw new BizException(ErrorCode.STATE_CONFLICT);
    }

    public static boolean requiresAudit(String from, String to) {
        return AUDITED.contains(from + ">" + to);
    }
}
