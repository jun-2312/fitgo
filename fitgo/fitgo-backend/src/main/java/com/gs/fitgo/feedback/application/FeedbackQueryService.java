package com.gs.fitgo.feedback.application;

import com.gs.fitgo.common.api.dto.DashboardView;
import com.gs.fitgo.feedback.domain.Feedback;
import java.util.List;
import java.util.Map;

/** M-06 对外只读接口。 */
public interface FeedbackQueryService {
    DashboardView dashboard(Long studentId);
    List<Feedback> list(Long relationId);
    Feedback find(Long feedbackId);

    /** 近 N 天内该关系下带疼痛部位的上报条数（负荷/恢复提示用）。 */
    int recentPainReports(Long relationId, int days);

    /** 教练待办中心：名下服务中/暂停/复盘学员待处理的训练后反馈（含疼痛高危标记与学员展示名）。 */
    List<Map<String, Object>> pendingTrainingFeedback(Long coachId);
}
