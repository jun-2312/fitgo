package com.gs.fitgo.plan.application;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisMapperBuilderAssistant;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.gs.fitgo.common.api.dto.PlanUpdateDTO;
import com.gs.fitgo.common.api.dto.RelationView;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.common.notify.NotifyService;
import com.gs.fitgo.plan.domain.DailySchedule;
import com.gs.fitgo.plan.domain.TrainingPlan;
import com.gs.fitgo.plan.repository.ExerciseMapper;
import com.gs.fitgo.plan.repository.PlanMapper;
import com.gs.fitgo.plan.repository.ScheduleMapper;
import com.gs.fitgo.relation.application.RelationQueryService;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * P0 计划并发保护：派发/撤回/改草稿/删草稿都以「原状态」为条件更新，
 * 影响行数为 0（被并发派发、撤回或换版抢占）时统一报 40905，且不产生归档、删日课、通知等副作用。
 */
class PlanConcurrencyGuardTest {
    private static final long PLAN_ID = 7001L;
    private static final long COACH_ID = 2001L;
    private static final long REL_ID = 5001L;

    private PlanMapper plans;
    private ScheduleMapper schedules;
    private ExerciseMapper exercises;
    private RelationQueryService relations;
    private NotifyService notify;
    private PlanCommandServiceImpl service;

    @BeforeAll
    static void initLambdaCache() {
        var assistant = new MybatisMapperBuilderAssistant(new MybatisConfiguration(), "com.gs.fitgo");
        TableInfoHelper.initTableInfo(assistant, TrainingPlan.class);
        TableInfoHelper.initTableInfo(assistant, DailySchedule.class);
    }

    @BeforeEach
    void setUp() {
        plans = mock(PlanMapper.class);
        schedules = mock(ScheduleMapper.class);
        exercises = mock(ExerciseMapper.class);
        notify = mock(NotifyService.class);
        relations = mock(RelationQueryService.class);
        service = new PlanCommandServiceImpl(plans, schedules, exercises, relations, notify);
    }

    private TrainingPlan draft() {
        TrainingPlan p = new TrainingPlan();
        p.setPlanId(PLAN_ID);
        p.setRelationId(REL_ID);
        p.setVersionNo(2);
        p.setTotalWeeks(4);
        p.setWeeklyDays(3);
        p.setSplitPattern("全身分化");
        p.setStatus("DRAFT");
        p.setCreatedBy(COACH_ID);
        when(plans.selectById(PLAN_ID)).thenReturn(p);
        return p;
    }

    @Test
    void 并发派发时条件更新影响0行报40905且不归档不删日课不发通知() {
        draft();
        when(plans.update(any(), any())).thenReturn(0);
        when(plans.selectList(any())).thenReturn(List.of());

        BizException e = assertThrows(BizException.class, () -> service.dispatch(PLAN_ID, COACH_ID, null));
        assertEquals(ErrorCode.STATE_CONFLICT, e.getErrorCode());
        assertTrue(e.getMessage().contains("计划状态已发生变化"));
        verify(schedules, never()).delete(any());
        verify(notify, never()).pushTo(anyLong(), anyString(), anyString());
    }

    @Test
    void 派发成功抢占后返回已派发状态() {
        draft();
        when(plans.update(any(), any())).thenReturn(1);
        when(plans.selectList(any())).thenReturn(List.of());
        when(schedules.selectList(any())).thenReturn(List.of());

        Map<String, Object> out = service.dispatch(PLAN_ID, COACH_ID, null);
        assertEquals("DISPATCHED", out.get("status"));
        assertEquals(PLAN_ID, out.get("planId"));
        // 只做一次状态抢占更新（没有旧版本需要归档）
        verify(plans, times(1)).update(any(), any());
        verify(notify, never()).pushTo(anyLong(), anyString(), anyString());
    }

    @Test
    void 日课撤回条件更新影响0行报40905() {
        when(schedules.update(any(), any())).thenReturn(0);
        BizException e = assertThrows(BizException.class, () -> service.revertToConfirmed(9001L));
        assertEquals(ErrorCode.STATE_CONFLICT, e.getErrorCode());
        assertTrue(e.getMessage().contains("日课状态已发生变化"));

        when(schedules.update(any(), any())).thenReturn(1);
        assertDoesNotThrow(() -> service.revertToConfirmed(9001L));
    }

    @Test
    void 打卡置已完成与重复确认均为幂等条件更新不报错() {
        when(schedules.update(any(), any())).thenReturn(0);
        assertDoesNotThrow(() -> service.markCheckedIn(9001L));
        verify(schedules).update(any(), any());

        draft();
        TrainingPlan p = plans.selectById(PLAN_ID);
        p.setStatus("DISPATCHED");
        p.setReceivedAt(java.time.LocalDateTime.now().minusHours(1));
        DailySchedule pending = new DailySchedule();
        pending.setScheduleId(9002L);
        pending.setPlanId(PLAN_ID);
        pending.setScheduleStatus("PENDING");
        when(schedules.selectById(9002L)).thenReturn(pending);
        RelationView rel = new RelationView();
        rel.setRelationId(REL_ID);
        rel.setStudentId(1001L);
        when(relations.findById(REL_ID)).thenReturn(rel);
        when(plans.update(any(), any())).thenReturn(0);
        when(schedules.selectList(any())).thenReturn(List.of(pending));
        when(schedules.update(any(), any())).thenReturn(0);

        assertDoesNotThrow(() -> service.ack(9002L, 1001L));
    }

    @Test
    void 并发派发后改草稿或删草稿报40905且不清空日课() {
        draft();
        when(plans.update(any(), any())).thenReturn(0);
        PlanUpdateDTO dto = new PlanUpdateDTO();
        dto.setTrainingDays(List.of(java.time.LocalDate.now().getDayOfWeek().getValue()));

        BizException e1 = assertThrows(BizException.class,
                () -> service.updateDraft(PLAN_ID, COACH_ID, dto));
        assertEquals(ErrorCode.STATE_CONFLICT, e1.getErrorCode());
        verify(schedules, never()).delete(any());

        when(plans.delete(any())).thenReturn(0);
        BizException e2 = assertThrows(BizException.class, () -> service.deleteDraft(PLAN_ID, COACH_ID));
        assertEquals(ErrorCode.STATE_CONFLICT, e2.getErrorCode());
        verify(schedules, never()).delete(any());
    }

    @Test
    void 删除草稿成功时条件删除影响1行并清理日课() {
        draft();
        when(plans.delete(any())).thenReturn(1);
        when(schedules.selectList(any())).thenReturn(List.of());

        assertDoesNotThrow(() -> service.deleteDraft(PLAN_ID, COACH_ID));
        verify(plans).delete(any());
    }
}
