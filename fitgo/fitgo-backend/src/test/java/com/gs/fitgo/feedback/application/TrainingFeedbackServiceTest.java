package com.gs.fitgo.feedback.application;

import com.gs.fitgo.common.api.dto.RelationView;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.common.notify.NotifyService;
import com.gs.fitgo.common.port.StudentDirectory;
import com.gs.fitgo.feedback.domain.TrainingFeedback;
import com.gs.fitgo.feedback.repository.TrainingFeedbackMapper;
import com.gs.fitgo.relation.application.RelationQueryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class TrainingFeedbackServiceTest {
    private TrainingFeedbackMapper mapper;
    private RelationQueryService relations;
    private NotifyService notify;
    private StudentDirectory students;
    private TrainingFeedbackService service;
    private RelationView rel;

    @BeforeEach
    void setUp() {
        mapper = mock(TrainingFeedbackMapper.class);
        relations = mock(RelationQueryService.class);
        notify = mock(NotifyService.class);
        students = mock(StudentDirectory.class);
        service = new TrainingFeedbackService(mapper, relations, notify, students);
        rel = new RelationView();
        rel.setRelationId(11L);
        rel.setStudentId(21L);
        rel.setCoachId(31L);
        rel.setRelationStatus("RS_04");
        rel.setStudentName("小明");
        when(relations.listByStudent(21L)).thenReturn(List.of(rel));
    }

    @Test
    void submit_requires_active_relation() {
        when(relations.listByStudent(99L)).thenReturn(List.of());
        BizException e = assertThrows(BizException.class,
                () -> service.submit(99L, Map.of("fatigue", 5)));
        assertEquals(ErrorCode.RELATION_INVALID, e.getErrorCode());
        verify(mapper, never()).insert(any(TrainingFeedback.class));
    }

    @Test
    void submit_persists_and_notifies_coach() {
        Map<String, Object> out = service.submit(21L, Map.of("fatigue", 7, "soreness", 5, "painParts", "膝", "exerciseName", "杠铃深蹲"));
        assertEquals("PENDING", out.get("status"));
        assertEquals(11L, out.get("relationId"));
        assertEquals("杠铃深蹲", out.get("exerciseName"));
        ArgumentCaptor<TrainingFeedback> cap = ArgumentCaptor.forClass(TrainingFeedback.class);
        verify(mapper).insert(cap.capture());
        assertEquals("膝", cap.getValue().getPainParts());
        assertEquals("杠铃深蹲", cap.getValue().getExerciseName());
        assertEquals(7, cap.getValue().getFatigue());
        verify(notify).pushTo(eq(31L), eq("TRAIN_FEEDBACK"), contains("相关动作：杠铃深蹲"));
        verify(notify).pushTo(eq(31L), eq("TRAIN_FEEDBACK"), contains("【疼痛反馈·请优先处理】"));
        verify(notify).pushTo(eq(31L), eq("TRAIN_FEEDBACK"), contains("暂停该动作"));
        // 疼痛反馈固定带安全提示与高危标记，不给医疗建议
        assertEquals(true, out.get("highRisk"));
        assertTrue(String.valueOf(out.get("safetyTip")).contains("暂停该动作"));
        assertTrue(String.valueOf(out.get("safetyTip")).contains("必要时咨询专业人士"));
    }

    @Test
    void feedback_without_pain_is_not_high_risk_but_still_carries_safety_tip() {
        Map<String, Object> out = service.submit(21L, Map.of("fatigue", 6, "note", "状态一般"));
        assertEquals(false, out.get("highRisk"));
        assertTrue(String.valueOf(out.get("safetyTip")).contains("必要时咨询专业人士"));
        verify(notify).pushTo(eq(31L), eq("TRAIN_FEEDBACK"),
                org.mockito.ArgumentMatchers.<String>argThat(m -> m != null && !m.contains("【疼痛反馈")));
        verify(notify).pushTo(eq(31L), eq("TRAIN_FEEDBACK"), contains("训练后反馈"));
    }

    @Test
    void submit_rejects_empty_or_out_of_range_values() {
        assertThrows(BizException.class, () -> service.submit(21L, Map.of()));
        BizException e = assertThrows(BizException.class, () -> service.submit(21L, Map.of("fatigue", 11)));
        assertEquals(ErrorCode.PARAM_INVALID, e.getErrorCode());
    }

    @Test
    void handle_only_by_owner_coach_and_marks_handled() {
        TrainingFeedback row = new TrainingFeedback();
        row.setFeedbackId(5L);
        row.setRelationId(11L);
        row.setStudentId(21L);
        row.setStatus("PENDING");
        when(mapper.selectById(5L)).thenReturn(row);
        when(relations.findById(11L)).thenReturn(rel);

        assertThrows(BizException.class, () -> service.handle(999L, 5L, "收到"));
        Map<String, Object> out = service.handle(31L, 5L, "降到 60% 强度");
        assertEquals("HANDLED", out.get("status"));
        assertEquals("降到 60% 强度", out.get("reply"));
        assertNotNull(out.get("handledAt"));
        verify(mapper).updateById(row);
        verify(notify).pushTo(eq(21L), eq("TRAIN_FEEDBACK_REPLY"), contains("降到 60% 强度"));
    }

    @Test
    void handle_without_reply_still_notifies_student() {
        TrainingFeedback row = new TrainingFeedback();
        row.setFeedbackId(6L);
        row.setRelationId(11L);
        row.setStudentId(21L);
        row.setStatus("PENDING");
        when(mapper.selectById(6L)).thenReturn(row);
        when(relations.findById(11L)).thenReturn(rel);

        Map<String, Object> out = service.handle(31L, 6L, "   ");
        assertEquals("HANDLED", out.get("status"));
        assertNull(out.get("reply"));
        verify(notify).pushTo(eq(21L), eq("TRAIN_FEEDBACK_REPLY"), contains("已处理"));
    }

    @Test
    void listForStudent_returns_own_feedback_with_reply() {
        TrainingFeedback row = new TrainingFeedback();
        row.setFeedbackId(7L);
        row.setRelationId(11L);
        row.setStudentId(21L);
        row.setExerciseName("深蹲");
        row.setStatus("HANDLED");
        row.setReply("改天再练腿");
        when(mapper.selectList(any())).thenReturn(List.of(row));

        List<Map<String, Object>> list = service.listForStudent(21L, 20);
        assertEquals(1, list.size());
        assertEquals("改天再练腿", list.get(0).get("reply"));
        assertEquals("深蹲", list.get(0).get("exerciseName"));
    }

    @Test
    void countsForCoach_returns_pending_and_handled_numbers() {
        when(relations.listByCoach(31L)).thenReturn(List.of(rel));
        when(mapper.selectCount(any())).thenReturn(2L, 5L);
        Map<String, Object> counts = service.countsForCoach(31L);
        assertEquals(2, counts.get("pending"));
        assertEquals(5, counts.get("handled"));
    }
}
