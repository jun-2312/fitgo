package com.gs.fitgo.common.port;

/**
 * 打卡日期端口：接口在 M-09，实现在 M-05。
 * 仅供上游模块（如 M-03 关系列表）读取低敏的「最近一次打卡日期」，避免依赖 M-05 内部实现。
 */
public interface CheckinDatePort {
    /** 最近一次有效打卡日期（yyyy-MM-dd），无记录返回 null。低敏：只给日期，不含重量与组次明细。 */
    String lastCheckinDate(Long studentId);
}
