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
import com.gs.fitgo.common.event.DomainEvent;
import com.gs.fitgo.common.event.DomainEventPublisher;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.common.idempotency.IdempotencyGuard;
import com.gs.fitgo.common.photo.PhotoService;
import com.gs.fitgo.plan.application.PlanCommandService;
import com.gs.fitgo.plan.application.PlanQueryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

/** C2 回归：正常打卡不能提前完成未来日课，失败时不产生任何业务写入且释放幂等键。 */
class CheckinFutureDateGuardTest {

    private static final long STUDENT_ID = 1001L;
    private static final long SCHEDULE_ID = 9001L;
    private static final String IDEM_KEY = "future-checkin-guard";

    private CheckinMapper sets;
    private SessionMapper sessions;
    private SummaryMapper summaries;
    private PlanQueryService plans;
    private PlanCommandService planCommands;
    private IdempotencyGuard idem;
    private DomainEventPublisher events;
    private AuditLogger audit;
    private CheckinCommandServiceImpl service;

    @BeforeEach
    void setUp() {
        sets = mock(CheckinMapper.class);
        sessions = mock(SessionMapper.class);
        summaries = mock(SummaryMapper.class);
        plans = mock(PlanQueryService.class);
        planCommands = mock(PlanCommandService.class);
        idem = mock(IdempotencyGuard.class);
        events = mock(DomainEventPublisher.class);
        PhotoService photos = mock(PhotoService.class);
        audit = mock(AuditLogger.class);
        service = new CheckinCommandServiceImpl(sets, sessions, summaries, plans, planCommands,
                idem, events, photos, audit);
    }

    @Test
    void 未来日课打卡被拒绝且不产生任何写入() {
        ScheduleView sched = new ScheduleView();
        sched.setScheduleId(SCHEDULE_ID);
        sched.setPlanId(7001L);
        sched.setTrainDate(LocalDate.now().plusDays(1).toString());
        sched.setScheduleStatus("CONFIRMED");
        when(plans.findSchedule(SCHEDULE_ID)).thenReturn(sched);
        when(plans.scheduleOwner(SCHEDULE_ID)).thenReturn(STUDENT_ID);

        BizException e = assertThrows(BizException.class,
                () -> service.submit(STUDENT_ID, validDto()));
        assertEquals(ErrorCode.STATE_CONFLICT, e.getErrorCode());
        assertTrue(e.getMessage().contains("未来"));

        verify(idem).begin(IDEM_KEY);
        verify(idem).release(IDEM_KEY);
        verify(plans, never()).exerciseSets(anyLong());
        verify(sessions, never()).insert(any(TrainingSession.class));
        verify(sessions, never()).updateById(any(TrainingSession.class));
        verify(sets, never()).insert(any(SetRecord.class));
        verify(sets, never()).updateById(any(SetRecord.class));
        verify(summaries, never()).insert(any(CheckinSummary.class));
        verify(summaries, never()).updateById(any(CheckinSummary.class));
        verify(planCommands, never()).markCheckedIn(anyLong());
        verify(events, never()).publish(any(DomainEvent.class));
        verify(audit, never()).log(any(), any(), any(), any(), any(), any(), any());
    }

    private CheckinSubmitDTO validDto() {
        CheckinSetDTO set = new CheckinSetDTO();
        set.setSetNo(1);
        set.setWeightKg(BigDecimal.valueOf(50));
        set.setReps(10);
        set.setRpe(BigDecimal.valueOf(7));

        CheckinSubmitDTO dto = new CheckinSubmitDTO();
        dto.setScheduleId(SCHEDULE_ID);
        dto.setIdempotencyKey(IDEM_KEY);
        dto.setSets(List.of(set));
        return dto;
    }
}
