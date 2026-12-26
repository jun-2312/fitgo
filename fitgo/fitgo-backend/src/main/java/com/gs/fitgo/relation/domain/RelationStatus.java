package com.gs.fitgo.relation.domain;

/**
 * 关系状态 RS-01～RS-07（需求报告分析书口径，为唯一权威；概要设计 C1 表述差异以此为准）。
 * 迁移 T-01～T-10 见需求报告分析书；T-04、T-06、T-07、T-10 必须写入不可篡改审计日志。
 */
public enum RelationStatus {
    RS_01("未绑定"),
    RS_02("申请中／已被邀请"),
    RS_03("双向确认＋数据授权"),
    RS_04("服务中"),
    RS_05("暂停"),
    RS_06("周期复盘"),
    RS_07("已解绑");

    private final String label;

    RelationStatus(String label) { this.label = label; }

    public String getLabel() { return label; }
}
