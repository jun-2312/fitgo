package com.gs.fitgo.checkin.application;

import com.gs.fitgo.checkin.repository.CheckinMapper;
import com.gs.fitgo.checkin.repository.SessionMapper;
import com.gs.fitgo.checkin.repository.SummaryMapper;
import com.gs.fitgo.common.api.dto.CheckinSetDTO;
import com.gs.fitgo.common.api.dto.CheckinSubmitDTO;
import com.gs.fitgo.common.api.dto.ScheduleView;
import com.gs.fitgo.common.audit.AuditLogger;
import com.gs.fitgo.common.event.DomainEventPublisher;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.common.idempotency.IdempotencyGuard;
import com.gs.fitgo.common.photo.PhotoService;
import com.gs.fitgo.plan.application.PlanCommandService;
import com.gs.fitgo.plan.application.PlanQueryService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 规则一致性回归：正常打卡只认今天，历史日课必须走有窗口与审计的补交接口。 */
class CheckinPastDateGuardTest {
    @Test
    void 对过去日课直接打卡被拒绝且不落库() {
        CheckinMapper sets = mock(CheckinMapper.class);
        SessionMapper sessions = mock(SessionMapper.class);
        SummaryMapper summaries = mock(SummaryMapper.class);
        PlanQueryService plans = mock(PlanQueryService.class);
        IdempotencyGuard idem = mock(IdempotencyGuard.class);
        CheckinCommandServiceImpl service = new CheckinCommandServiceImpl(sets, sessions, summaries, plans,
                mock(PlanCommandService.class), idem, mock(DomainEventPublisher.class),
                mock(PhotoService.class), mock(AuditLogger.class));

        ScheduleView sched = new ScheduleView();
        sched.setScheduleId(9001L);
        sched.setPlanId(7001L);
        sched.setTrainDate(LocalDate.now().minusDays(20).toString());
        sched.setScheduleStatus("CONFIRMED");
        when(plans.findSchedule(9001L)).thenReturn(sched);
        when(plans.scheduleOwner(9001L)).thenReturn(1001L);

        CheckinSetDTO set = new CheckinSetDTO();
        set.setSetNo(1);
        set.setWeightKg(BigDecimal.valueOf(50));
        set.setReps(10);
        set.setRpe(BigDecimal.valueOf(7));
        CheckinSubmitDTO dto = new CheckinSubmitDTO();
        dto.setScheduleId(9001L);
        dto.setIdempotencyKey("past-date-guard");
        dto.setSets(List.of(set));

        BizException e = assertThrows(BizException.class, () -> service.submit(1001L, dto));
        assertEquals(ErrorCode.STATE_CONFLICT, e.getErrorCode());
        assertTrue(e.getMessage().contains("补交"));
        verify(idem).release("past-date-guard");
        verifyNoInteractions(sessions, summaries);
        verify(sets, never()).insert(any(com.gs.fitgo.checkin.domain.SetRecord.class));
    }
}
