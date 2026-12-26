package com.gs.fitgo.admin.application;

import java.util.Map;

/** M-08 平台运营看板：学员/教练/关系规模、近 7 日打卡趋势、完课率、待处理事项与教练负荷。仅元数据，不含明细。 */
public interface AdminDashboardService {

    /** 看板数据：所有字段都是汇总口径，学员侧只给数量与组数，不暴露任何个人训练明细。 */
    Map<String, Object> dashboard();
}
