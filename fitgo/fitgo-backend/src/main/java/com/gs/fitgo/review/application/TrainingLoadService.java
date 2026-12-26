package com.gs.fitgo.review.application;

import com.gs.fitgo.checkin.application.CheckinQueryService;
import com.gs.fitgo.common.api.dto.DailySetStat;
import com.gs.fitgo.common.api.dto.RelationView;
import com.gs.fitgo.feedback.application.FeedbackQueryService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** 训练负荷与恢复度：汇总打卡量 + 疼痛上报，供学员/教练查看并联动计划减载建议。 */
@Service
@Transactional(readOnly = true)
public class TrainingLoadService {
    private final CheckinQueryService checkins;
    private final FeedbackQueryService feedbacks;

    public TrainingLoadService(CheckinQueryService checkins, FeedbackQueryService feedbacks) {
        this.checkins = checkins;
        this.feedbacks = feedbacks;
    }

    public Map<String, Object> load(RelationView rel, int weeks) {
        int wks = Math.min(Math.max(weeks, 4), 16);
        LocalDate today = LocalDate.now();
        LocalDate from = today.minusDays(wks * 7L - 1);
        List<DailySetStat> daily = checkins.dailyStats(rel.getStudentId(), from, today);
        int pain = feedbacks.recentPainReports(rel.getRelationId(), 7);
        Map<String, Object> out = TrainingLoadCalculator.calculate(daily, pain, wks, today);
        out.put("relationId", rel.getRelationId());
        out.put("studentId", rel.getStudentId());
        out.put("studentName", rel.getStudentName());
        return out;
    }

    /** 未绑定关系时给前端一份稳定的空结构，避免页面出现空白卡片。 */
    public Map<String, Object> emptyLoad() {
        Map<String, Object> out = TrainingLoadCalculator.calculate(List.of(), 0, 8, LocalDate.now());
        out.put("relationId", null);
        out.put("studentId", null);
        out.put("studentName", null);
        return out;
    }
}
