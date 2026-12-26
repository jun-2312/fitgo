package com.gs.fitgo.common.annotation;

/** 四类逐项授权编码（DT-06.grant_type），默认全关，无「一键全选同意」。 */
public enum GrantType {
    PROFILE_BODY("个人画像与体测数据", "立即隐藏画像页，接口返回 40901"),
    PLAN_SCHEDULE("训练计划与日课表", "停止派发与查看，历史计划转只读摘要"),
    CHECKIN_DETAIL("打卡明细", "停止查看新增明细，照片链接全部失效"),
    BODY_REPORT("身体指标与阶段报告", "停止生成与查看报告，已生成报告不可再访问");

    private final String label;
    private final String revokeEffect;

    GrantType(String label, String revokeEffect) {
        this.label = label;
        this.revokeEffect = revokeEffect;
    }

    public String getLabel() { return label; }
    public String getRevokeEffect() { return revokeEffect; }
}
