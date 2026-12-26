package com.gs.fitgo.review.controller;

import com.gs.fitgo.common.annotation.GrantType;
import com.gs.fitgo.common.api.dto.BodyMetricDTO;
import com.gs.fitgo.common.api.dto.RelationView;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.common.security.CurrentUserHolder;
import com.gs.fitgo.profile.application.BodyMetricService;
import com.gs.fitgo.relation.application.RelationQueryService;
import com.gs.fitgo.review.application.CoachTodoService;
import com.gs.fitgo.review.application.CoachWorkbenchService;
import com.gs.fitgo.review.application.StudentArchiveService;
import com.gs.fitgo.review.application.TrainingLoadService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class InsightControllerMetricsTest {
    private RelationQueryService relations;
    private BodyMetricService metrics;
    private InsightController controller;
    private RelationView rel;

    @BeforeEach
    void setUp() {
        TrainingLoadService loads = mock(TrainingLoadService.class);
        CoachWorkbenchService workbench = mock(CoachWorkbenchService.class);
        StudentArchiveService archives = mock(StudentArchiveService.class);
        relations = mock(RelationQueryService.class);
        metrics = mock(BodyMetricService.class);
        controller = new InsightController(loads, workbench, archives, relations, metrics, mock(CoachTodoService.class));
        rel = new RelationView();
        rel.setRelationId(11L);
        rel.setStudentId(21L);
        rel.setCoachId(31L);
        rel.setRelationStatus("RS_04");
        when(relations.findById(11L)).thenReturn(rel);
        CurrentUserHolder.set(new CurrentUserHolder.CurrentUser(31L, "COACH", "t"));
    }

    @AfterEach
    void tearDown() {
        CurrentUserHolder.clear();
    }

    @Test
    void metrics_returns_explicit_message_when_not_granted() {
        when(relations.isGranted(11L, GrantType.PROFILE_BODY)).thenReturn(false);
        Map<String, Object> data = controller.relationMetrics(11L, 180).getData();
        assertEquals(false, data.get("granted"));
        assertTrue(String.valueOf(data.get("message")).contains("未授权"));
        assertEquals(List.of(), data.get("metrics"));
        verify(metrics, never()).range(any(), any(), any());
    }

    @Test
    void metrics_returns_body_records_when_granted() {
        when(relations.isGranted(11L, GrantType.PROFILE_BODY)).thenReturn(true);
        BodyMetricDTO dto = new BodyMetricDTO();
        dto.setRecordDate("2026-12-27");
        dto.setWeightKg(new BigDecimal("66.2"));
        when(metrics.range(eq(21L), any(), any())).thenReturn(List.of(dto));
        Map<String, Object> data = controller.relationMetrics(11L, 180).getData();
        assertEquals(true, data.get("granted"));
        assertEquals(1, ((List<?>) data.get("metrics")).size());
    }

    @Test
    void metrics_rejects_other_coach_and_student_role() {
        rel.setCoachId(99L);
        BizException e = assertThrows(BizException.class, () -> controller.relationMetrics(11L, 180));
        assertEquals(ErrorCode.FORBIDDEN_ROLE, e.getErrorCode());

        rel.setCoachId(31L);
        CurrentUserHolder.set(new CurrentUserHolder.CurrentUser(21L, "STUDENT", "t"));
        BizException e2 = assertThrows(BizException.class, () -> controller.relationMetrics(11L, 180));
        assertEquals(ErrorCode.FORBIDDEN_ROLE, e2.getErrorCode());
    }
}
