package com.gs.fitgo.feedback.application;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.gs.fitgo.checkin.application.CheckinQueryService;
import com.gs.fitgo.common.api.dto.DashboardView;
import com.gs.fitgo.common.api.dto.RelationView;
import com.gs.fitgo.common.port.StudentDirectory;
import com.gs.fitgo.feedback.domain.Feedback;
import com.gs.fitgo.feedback.domain.TrainingFeedback;
import com.gs.fitgo.feedback.repository.FeedbackMapper;
import com.gs.fitgo.feedback.repository.TrainingFeedbackMapper;
import com.gs.fitgo.relation.application.RelationQueryService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
public class FeedbackQueryServiceImpl implements FeedbackQueryService {
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private final FeedbackMapper mapper;
    private final TrainingFeedbackMapper trainingFeedback;
    private final CheckinQueryService checkins;
    private final RelationQueryService relations;
    private final StudentDirectory students;

    public FeedbackQueryServiceImpl(FeedbackMapper mapper, TrainingFeedbackMapper trainingFeedback,
                                    CheckinQueryService checkins, RelationQueryService relations,
                                    StudentDirectory students) {
        this.mapper = mapper;
        this.trainingFeedback = trainingFeedback;
        this.checkins = checkins;
        this.relations = relations;
        this.students = students;
    }

    @Override
    public DashboardView dashboard(Long studentId) { return checkins.dashboard(studentId); }

    @Override
    public List<Feedback> list(Long relationId) {
        if (relationId == null) return List.of();
        return mapper.selectList(Wrappers.<Feedback>lambdaQuery()
                .eq(Feedback::getRelationId, relationId).orderByDesc(Feedback::getCreatedAt));
    }

    @Override
    public Feedback find(Long feedbackId) {
        return feedbackId == null ? null : mapper.selectById(feedbackId);
    }

    @Override
    public int recentPainReports(Long relationId, int days) {
        if (relationId == null) return 0;
        int n = Math.min(Math.max(days, 1), 90);
        Long cnt = trainingFeedback.selectCount(Wrappers.<TrainingFeedback>lambdaQuery()
                .eq(TrainingFeedback::getRelationId, relationId)
                .isNotNull(TrainingFeedback::getPainParts)
                .ne(TrainingFeedback::getPainParts, "")
                .ge(TrainingFeedback::getCreatedAt, java.time.LocalDateTime.now().minusDays(n)));
        return cnt == null ? 0 : cnt.intValue();
    }

    @Override
    public List<Map<String, Object>> pendingTrainingFeedback(Long coachId) {
        if (coachId == null) return List.of();
        List<Long> relIds = new ArrayList<>();
        Map<Long, String> names = new LinkedHashMap<>();
        for (RelationView r : relations.listByCoach(coachId)) {
            String st = r.getRelationStatus();
            if (!"RS_04".equals(st) && !"RS_05".equals(st) && !"RS_06".equals(st)) continue;
            relIds.add(r.getRelationId());
            String name = r.getStudentId() == null ? null : students.displayName(r.getStudentId());
            if (name == null || name.isBlank()) name = r.getStudentName();
            if (name == null || name.isBlank()) name = "学员";
            names.put(r.getRelationId(), name);
        }
        if (relIds.isEmpty()) return List.of();
        List<TrainingFeedback> rows = trainingFeedback.selectList(Wrappers.<TrainingFeedback>lambdaQuery()
                .in(TrainingFeedback::getRelationId, relIds)
                .eq(TrainingFeedback::getStatus, "PENDING")
                .orderByDesc(TrainingFeedback::getCreatedAt)
                .last("LIMIT 100"));
        List<Map<String, Object>> out = new ArrayList<>();
        for (TrainingFeedback r : rows) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("feedbackId", r.getFeedbackId());
            m.put("relationId", r.getRelationId());
            m.put("studentName", names.get(r.getRelationId()));
            m.put("painParts", r.getPainParts());
            m.put("exerciseName", r.getExerciseName());
            m.put("fatigue", r.getFatigue());
            m.put("soreness", r.getSoreness());
            boolean highRisk = r.getPainParts() != null && !r.getPainParts().isBlank();
            m.put("highRisk", highRisk);
            m.put("safetyTip", TrainingFeedbackService.PAIN_SAFETY_TIP);
            m.put("createdAt", r.getCreatedAt() == null ? null : r.getCreatedAt().format(FMT));
            out.add(m);
        }
        return out;
    }
}
