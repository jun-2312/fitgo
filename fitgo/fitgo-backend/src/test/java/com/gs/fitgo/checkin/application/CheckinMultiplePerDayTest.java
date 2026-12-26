package com.gs.fitgo.checkin.application;

import com.gs.fitgo.checkin.domain.CheckinSummary;
import com.gs.fitgo.checkin.domain.SetRecord;
import com.gs.fitgo.checkin.domain.TrainingSession;
import com.gs.fitgo.checkin.repository.CheckinMapper;
import com.gs.fitgo.checkin.repository.SessionMapper;
import com.gs.fitgo.checkin.repository.SummaryMapper;
import com.gs.fitgo.common.api.dto.CheckinSetDTO;
import com.gs.fitgo.common.api.dto.CheckinSubmitDTO;
import com.gs.fitgo.common.api.dto.ScheduleView;
import com.gs.fitgo.common.audit.AuditLogger;
import com.gs.fitgo.common.event.DomainEventPublisher;
import com.gs.fitgo.common.idempotency.IdempotencyGuard;
import com.gs.fitgo.common.photo.PhotoService;
import com.gs.fitgo.plan.application.PlanCommandService;
import com.gs.fitgo.plan.application.PlanQueryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

/** 一天多次打卡回归：同日不同日课都能提交，汇总按当天全部会话累加而不是被后一次覆盖。 */
class CheckinMultiplePerDayTest {
    private static final long STUDENT_ID = 1001L;
    private static final long SCHEDULE_1 = 9001L;
    private static final long SCHEDULE_2 = 9002L;
    private static final LocalDate TODAY = LocalDate.now();

    private CheckinMapper sets;
    private SessionMapper sessions;
    private SummaryMapper summaries;
    private PlanQueryService plans;
    private PlanCommandService planCommands;
    private CheckinCommandServiceImpl service;

    @BeforeEach
    void setUp() {
        sets = mock(CheckinMapper.class);
        sessions = mock(SessionMapper.class);
        summaries = mock(SummaryMapper.class);
        plans = mock(PlanQueryService.class);
        planCommands = mock(PlanCommandService.class);
        IdempotencyGuard idem = mock(IdempotencyGuard.class);
        service = new CheckinCommandServiceImpl(sets, sessions, summaries, plans, planCommands,
                idem, mock(DomainEventPublisher.class), mock(PhotoService.class), mock(AuditLogger.class));
    }

    @Test
    void 同日两节日课都能打卡且汇总累加() {
        when(plans.findSchedule(SCHEDULE_1)).thenReturn(sched(SCHEDULE_1));
        when(plans.findSchedule(SCHEDULE_2)).thenReturn(sched(SCHEDULE_2));
        when(plans.scheduleOwner(anyLong())).thenReturn(STUDENT_ID);
        when(plans.exerciseSets(anyLong())).thenReturn(Map.of());
        when(sessions.selectOne(any())).thenReturn(null);
        when(sets.selectOne(any(com.baomidou.mybatisplus.core.conditions.Wrapper.class))).thenReturn(null);
        when(sets.selectList(any(com.baomidou.mybatisplus.core.conditions.Wrapper.class))).thenReturn(List.of());
        // 当天两次训练共 20 组、1120 kg，计划组数 20
        when(sets.dayAggregate(eqLong(STUDENT_ID), any(), any()))
                .thenReturn(Map.of("doneSets", 20, "volumeKg", new BigDecimal("1120.0")));
        when(plans.plannedSetsOnDate(STUDENT_ID, TODAY)).thenReturn(20);
        when(summaries.selectOne(any(com.baomidou.mybatisplus.core.conditions.Wrapper.class))).thenReturn(null);
        // 会话收尾走版本号 CAS 更新，影响行数 1 表示本次抢到写入
        when(sessions.update(any(), any())).thenReturn(1);

        Map<String, Object> first = service.submit(STUDENT_ID, dto(SCHEDULE_1, "multi-day-1"));
        Map<String, Object> second = service.submit(STUDENT_ID, dto(SCHEDULE_2, "multi-day-2"));

        assertNotNull(first.get("sessionId"));
        assertNotNull(second.get("sessionId"));
        assertNotEquals(first.get("sessionId"), second.get("sessionId"));
        verify(sessions, times(2)).insert(any(TrainingSession.class));
        verify(planCommands).markCheckedIn(SCHEDULE_1);
        verify(planCommands).markCheckedIn(SCHEDULE_2);

        ArgumentCaptor<CheckinSummary> captor = ArgumentCaptor.forClass(CheckinSummary.class);
        verify(summaries, times(2)).insert(captor.capture());
        CheckinSummary last = captor.getAllValues().get(1);
        assertEquals(20, last.getDoneSets());
        assertEquals(20, last.getPlannedSets());
        assertEquals(0, new BigDecimal("1120.0").compareTo(last.getVolumeKg()));
        assertEquals(0, new BigDecimal("100.0").compareTo(last.getExecutionRate()));
    }

    private static Long eqLong(long v) { return org.mockito.ArgumentMatchers.eq(v); }

    private static ScheduleView sched(long id) {
        ScheduleView s = new ScheduleView();
        s.setScheduleId(id);
        s.setPlanId(7001L);
        s.setTrainDate(TODAY.toString());
        s.setScheduleStatus("CONFIRMED");
        return s;
    }

    private static CheckinSubmitDTO dto(long scheduleId, String idemKey) {
        CheckinSetDTO set = new CheckinSetDTO();
        set.setSetNo(1);
        set.setWeightKg(BigDecimal.valueOf(50));
        set.setReps(10);
        set.setRpe(BigDecimal.valueOf(7));
        CheckinSubmitDTO dto = new CheckinSubmitDTO();
        dto.setScheduleId(scheduleId);
        dto.setIdempotencyKey(idemKey);
        dto.setSets(List.of(set));
        return dto;
    }
}
