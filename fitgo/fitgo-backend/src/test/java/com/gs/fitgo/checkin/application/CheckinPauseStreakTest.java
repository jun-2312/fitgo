package com.gs.fitgo.checkin.application;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisMapperBuilderAssistant;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.gs.fitgo.checkin.domain.CheckinSummary;
import com.gs.fitgo.checkin.domain.TrainingSession;
import com.gs.fitgo.checkin.repository.CheckinMapper;
import com.gs.fitgo.checkin.repository.SessionMapper;
import com.gs.fitgo.checkin.repository.SummaryMapper;
import com.gs.fitgo.common.api.dto.CheckinSetDTO;
import com.gs.fitgo.common.api.dto.CheckinSubmitDTO;
import com.gs.fitgo.common.api.dto.PauseIntervalView;
import com.gs.fitgo.common.api.dto.ScheduleView;
import com.gs.fitgo.common.audit.AuditLogger;
import com.gs.fitgo.common.event.DomainEventPublisher;
import com.gs.fitgo.common.idempotency.IdempotencyGuard;
import com.gs.fitgo.common.photo.PhotoService;
import com.gs.fitgo.plan.application.PlanCommandService;
import com.gs.fitgo.plan.application.PlanQueryService;
import com.gs.fitgo.relation.application.RelationQueryService;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 暂停期连续天数口径：暂停期且没有打卡记录的日子不算断签，
 * 恢复后第一次打卡的连续天数接在暂停前最后一次记录之后（暂停期自己训练过则照常计入）。
 */
class CheckinPauseStreakTest {
    private static final long STUDENT_ID = 1001L;
    private static final long SCHEDULE_ID = 9001L;

    @BeforeAll
    static void initLambdaCache() {
        var assistant = new MybatisMapperBuilderAssistant(new MybatisConfiguration(), "com.gs.fitgo");
        TableInfoHelper.initTableInfo(assistant, TrainingSession.class);
    }

    @Test
    void 暂停期无记录不打断连续天数且恢复后顺延() {
        CheckinMapper sets = mock(CheckinMapper.class);
        SessionMapper sessions = mock(SessionMapper.class);
        SummaryMapper summaries = mock(SummaryMapper.class);
        PlanQueryService plans = mock(PlanQueryService.class);
        PlanCommandService planCommands = mock(PlanCommandService.class);
        RelationQueryService relations = mock(RelationQueryService.class);
        CheckinCommandServiceImpl service = new CheckinCommandServiceImpl(sets, sessions, summaries, plans,
                planCommands, mock(IdempotencyGuard.class), mock(DomainEventPublisher.class),
                mock(PhotoService.class), mock(AuditLogger.class));
        service.setRelations(relations);

        LocalDate today = LocalDate.now();
        ScheduleView sched = new ScheduleView();
        sched.setScheduleId(SCHEDULE_ID);
        sched.setPlanId(7001L);
        sched.setTrainDate(today.toString());
        sched.setScheduleStatus("CONFIRMED");
        when(plans.findSchedule(SCHEDULE_ID)).thenReturn(sched);
        when(plans.scheduleOwner(SCHEDULE_ID)).thenReturn(STUDENT_ID);
        when(plans.exerciseSets(SCHEDULE_ID)).thenReturn(Map.of());
        when(plans.plannedSetsOnDate(STUDENT_ID, today)).thenReturn(1);
        when(sessions.selectOne(any())).thenReturn(null);
        when(sessions.update(any(), any())).thenReturn(1);
        when(sets.selectOne(any())).thenReturn(null);
        when(sets.selectList(any())).thenReturn(List.of());
        when(sets.dayAggregate(eq(STUDENT_ID), any(), any()))
                .thenReturn(Map.of("doneSets", 1, "volumeKg", new BigDecimal("500.0")));

        // 昨天整天在暂停区间内（暂停只覆盖昨天 10:00~18:00，按整日口径豁免）
        PauseIntervalView pause = new PauseIntervalView(today.minusDays(1).atTime(10, 0), today.minusDays(1).atTime(18, 0));
        when(relations.pauseIntervalsOfStudent(STUDENT_ID)).thenReturn(List.of(pause));

        // 调用顺序：今天汇总(无) → 昨天(暂停且无记录) → 前天(有记录，连续 4 天)
        CheckinSummary beforePause = new CheckinSummary();
        beforePause.setStatDate(today.minusDays(2));
        beforePause.setStreakDays(4);
        when(summaries.selectOne(any())).thenReturn(null, null, beforePause);

        CheckinSetDTO set = new CheckinSetDTO();
        set.setSetNo(1);
        set.setWeightKg(BigDecimal.valueOf(50));
        set.setReps(10);
        set.setRpe(BigDecimal.valueOf(7));
        CheckinSubmitDTO dto = new CheckinSubmitDTO();
        dto.setScheduleId(SCHEDULE_ID);
        dto.setIdempotencyKey("pause-streak-key");
        dto.setSets(List.of(set));

        service.submit(STUDENT_ID, dto);

        ArgumentCaptor<CheckinSummary> captor = ArgumentCaptor.forClass(CheckinSummary.class);
        verify(summaries).insert(captor.capture());
        assertEquals(5, captor.getValue().getStreakDays(), "暂停日不算断签：应接在前天的 4 天之后");
    }
}
