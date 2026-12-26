package com.gs.fitgo.review.application;

import com.gs.fitgo.common.api.dto.AttendanceView;
import com.gs.fitgo.common.api.dto.CoachEvaluationsView;
import com.gs.fitgo.common.api.dto.ReportView;

/** M-07 对外只读接口：阶段报告与低敏出勤，均由打卡数据 + 计划量聚合。 */
public interface ReviewQueryService {
    ReportView report(Long relationId, Long studentId);

    /** 低敏出勤：应练/实练天数、最近打卡日、逐日状态，不含重量次数。 */
    AttendanceView attendance(Long relationId, Long studentId, int days);

    /** 教练查看自己的评分汇总与最近学员评价（仅本人数据）。 */
    CoachEvaluationsView coachEvaluations(Long coachId, int limit);
}
