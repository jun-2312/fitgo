package com.gs.fitgo.review.application;

import com.gs.fitgo.common.api.dto.ReportFeedbackDTO;
import com.gs.fitgo.common.api.dto.ReportFeedbackView;
import java.util.List;

/**
 * M-07 阶段报告的双向反馈：教练批注 + 学员主观反馈。
 * 归属约束：cycleId 在本系统内即关系标识（P-14 传 relationId），因此教练必须是该关系的教练、学员必须是该关系的学员。
 */
public interface ReportFeedbackService {

    /** 某报告下的全部批注/反馈，按时间升序。 */
    List<ReportFeedbackView> list(Long relationId, Long cycleId);

    /** 教练提交批注；relationId/cycleId 任取其一即可，内部按关系校验归属。 */
    ReportFeedbackView saveCoachNote(Long coachId, Long cycleId, ReportFeedbackDTO dto);

    /** 学员提交主观反馈（疲劳/酸痛/睡眠/疼痛部位/文字），至少填一项。 */
    ReportFeedbackView saveSelfReport(Long studentId, Long cycleId, ReportFeedbackDTO dto);
}
