package com.gs.fitgo.review.application;

import com.gs.fitgo.checkin.application.CheckinQueryService;
import com.gs.fitgo.common.annotation.GrantType;
import com.gs.fitgo.common.api.dto.BodyMetricDTO;
import com.gs.fitgo.common.api.dto.GrantItemDTO;
import com.gs.fitgo.common.api.dto.RelationView;
import com.gs.fitgo.common.port.StudentDirectory;
import com.gs.fitgo.feedback.application.FeedbackQueryService;
import com.gs.fitgo.profile.application.BodyMetricService;
import com.gs.fitgo.relation.application.RelationQueryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/** 教练待办中心：四类事项聚合、紧急度排序与隐私边界。 */
class CoachTodoServiceTest {
    private RelationQueryService relations;
    private FeedbackQueryService feedbacks;
    private CheckinQueryService checkins;
    private BodyMetricService metrics;
    private StudentDirectory directory;
    private CoachTodoService service;

    @BeforeEach
    void setUp() {
        relations = mock(RelationQueryService.class);
        feedbacks = mock(FeedbackQueryService.class);
        checkins = mock(CheckinQueryService.class);
        metrics = mock(BodyMetricService.class);
        directory = mock(StudentDirectory.class);
        service = new CoachTodoService(relations, feedbacks, checkins, metrics, directory);
    }

    private static RelationView rel(long relationId, long studentId, String status) {
        RelationView r = new RelationView();
        r.setRelationId(relationId);
        r.setStudentId(studentId);
        r.setCoachId(1L);
        r.setRelationStatus(status);
        r.setStudentName("学员" + studentId);
        return r;
    }

    private static Map<String, Object> feedback(long id, long relationId, String student, String pain) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("feedbackId", id);
        m.put("relationId", relationId);
        m.put("studentName", student);
        m.put("painParts", pain);
        m.put("exerciseName", "深蹲");
        m.put("highRisk", pain != null && !pain.isBlank());
        m.put("createdAt", "2026-12-27 10:00");
        return m;
    }

    @Test
    void 四类事项按紧急度排序且计数正确() {
        RelationView active = rel(11L, 101L, "RS_04");
        RelationView paused = rel(12L, 102L, "RS_05");
        when(relations.listByCoach(1L)).thenReturn(List.of(active, paused));
        when(feedbacks.pendingTrainingFeedback(1L)).thenReturn(List.of(
                feedback(501L, 11L, "小明", "膝"),
                feedback(502L, 11L, "小明", null)));

        GrantItemDTO expiring = new GrantItemDTO();
        expiring.setGrantType("PROFILE_BODY");
        expiring.setIsGranted(true);
        expiring.setValidUntil(LocalDate.now().plusDays(2) + "T10:00");
        GrantItemDTO far = new GrantItemDTO();
        far.setGrantType("BODY_REPORT");
        far.setIsGranted(true);
        far.setValidUntil(LocalDate.now().plusDays(20) + "T10:00");
        when(relations.listGrants(11L)).thenReturn(List.of(expiring, far));

        when(checkins.lastCheckinDate(101L)).thenReturn(LocalDate.now().minusDays(5).toString());
        when(relations.isGranted(11L, GrantType.PROFILE_BODY)).thenReturn(true);
        BodyMetricDTO m = new BodyMetricDTO();
        m.setRecordDate(LocalDate.now().minusDays(1).toString());
        m.setWeightKg(new BigDecimal("66.2"));
        m.setBodyFatPct(new BigDecimal("18.5"));
        when(metrics.range(eq(101L), any(), any())).thenReturn(List.of(m));
        when(directory.displayName(101L)).thenReturn("小明");

        Map<String, Object> out = service.todo(1L);

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) out.get("items");
        assertEquals(5, items.size());
        assertEquals("PAIN_FEEDBACK", items.get(0).get("type"));
        assertEquals("FEEDBACK", items.get(1).get("type"));
        assertEquals("GRANT_EXPIRING", items.get(2).get("type"));
        assertEquals("NO_CHECKIN", items.get(3).get("type"));
        assertEquals("NEW_METRIC", items.get(4).get("type"));
        assertTrue(String.valueOf(items.get(0).get("desc")).contains("暂停该动作"));
        assertEquals(5, out.get("total"));

        @SuppressWarnings("unchecked")
        Map<String, Object> summary = (Map<String, Object>) out.get("summary");
        assertEquals(2, summary.get("pendingFeedback"));
        assertEquals(1, summary.get("painFeedback"));
        assertEquals(1, summary.get("expiringGrants"));
        assertEquals(1, summary.get("inactiveStudents"));
        assertEquals(1, summary.get("newMetrics"));

        // 暂停中的关系不计入未打卡，也不读取身体数据
        verify(checkins, never()).lastCheckinDate(102L);
        verify(metrics, never()).range(eq(102L), any(), any());
    }

    @Test
    void 未授权身体数据时不读取体测记录() {
        when(relations.listByCoach(1L)).thenReturn(List.of(rel(11L, 101L, "RS_04")));
        when(feedbacks.pendingTrainingFeedback(1L)).thenReturn(List.of());
        when(relations.listGrants(11L)).thenReturn(List.of());
        when(checkins.lastCheckinDate(101L)).thenReturn(LocalDate.now().toString());
        when(relations.isGranted(11L, GrantType.PROFILE_BODY)).thenReturn(false);

        Map<String, Object> out = service.todo(1L);

        assertEquals(0, out.get("total"));
        assertEquals(0, ((List<?>) out.get("items")).size());
        verify(metrics, never()).range(any(), any(), any());
    }

    @Test
    void 没有需要处理的事项时返回空列表而不是报错() {
        when(relations.listByCoach(1L)).thenReturn(List.of());
        when(feedbacks.pendingTrainingFeedback(1L)).thenReturn(List.of());

        Map<String, Object> out = service.todo(1L);
        assertEquals(0, out.get("total"));
        assertTrue(((List<?>) out.get("items")).isEmpty());
    }
}
