package com.gs.fitgo.checkin.application;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisMapperBuilderAssistant;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.gs.fitgo.checkin.domain.CheckinSummary;
import com.gs.fitgo.checkin.domain.SetRecord;
import com.gs.fitgo.checkin.domain.TrainingSession;
import com.gs.fitgo.checkin.repository.CheckinMapper;
import com.gs.fitgo.checkin.repository.SessionMapper;
import com.gs.fitgo.checkin.repository.SummaryMapper;
import com.gs.fitgo.common.api.dto.CheckinBackfillDTO;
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
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * P0 幂等真正重放：
 * 1) 同键重复请求（首次已成功）直接返回首次结果 + replayed=true，不产生任何新的写入；
 * 2) 首次成功时把结果写入快照供后续回放；失败时释放键允许重提；
 * 3) 同一日课并发提交被唯一索引拦住时映射成 40905，而不是 500。
 */
class CheckinIdempotentReplayTest {
    private static final long STUDENT_ID = 1001L;
    private static final long SCHEDULE_ID = 9001L;
    private static final String KEY = "idem-replay-001";

    private CheckinMapper sets;
    private SessionMapper sessions;
    private SummaryMapper summaries;
    private PlanQueryService plans;
    private PlanCommandService planCommands;
    private IdempotencyGuard idem;
    private DomainEventPublisher events;
    private CheckinCommandServiceImpl service;

    @BeforeAll
    static void initLambdaCache() {
        var assistant = new MybatisMapperBuilderAssistant(new MybatisConfiguration(), "com.gs.fitgo");
        TableInfoHelper.initTableInfo(assistant, TrainingSession.class);
    }

    @BeforeEach
    void setUp() {
        sets = mock(CheckinMapper.class);
        sessions = mock(SessionMapper.class);
        summaries = mock(SummaryMapper.class);
        plans = mock(PlanQueryService.class);
        planCommands = mock(PlanCommandService.class);
        idem = mock(IdempotencyGuard.class);
        events = mock(DomainEventPublisher.class);
        service = new CheckinCommandServiceImpl(sets, sessions, summaries, plans, planCommands,
                idem, events, mock(PhotoService.class), mock(AuditLogger.class));
    }

    @Test
    void 重复提交直接回放首次结果且不写库() {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("sessionId", 7001L);
        snapshot.put("recordIds", List.of(8001L));
        snapshot.put("volumeKg", 1120.0);
        snapshot.put("executionRate", 100.0);
        snapshot.put("replayed", true);
        when(idem.begin(KEY)).thenReturn(new IdempotencyGuard.Replay(snapshot));
        when(plans.findSchedule(anyLong())).thenReturn(null);   // 一旦越过幂等层就会因日课不存在而失败

        Map<String, Object> out = service.submit(STUDENT_ID, submitDto(KEY));

        assertEquals(7001L, out.get("sessionId"));
        assertEquals(true, out.get("replayed"));
        verify(idem).begin(KEY);
        verify(idem, never()).complete(anyString(), anyMap());
        verify(idem, never()).release(anyString());
        verifyNoInteractions(sets, sessions, summaries, plans, planCommands, events);
    }

    @Test
    void 补交重复提交同样回放首次结果() {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("sessionId", 7002L);
        snapshot.put("trainDate", LocalDate.now().toString());
        snapshot.put("replayed", true);
        when(idem.begin("bf-key")).thenReturn(new IdempotencyGuard.Replay(snapshot));

        CheckinBackfillDTO dto = new CheckinBackfillDTO();
        dto.setTrainDate(LocalDate.now().toString());
        dto.setIdempotencyKey("bf-key");
        dto.setSets(List.of(set(1)));

        Map<String, Object> out = service.backfill(1L, "COACH", STUDENT_ID, dto);
        assertEquals(7002L, out.get("sessionId"));
        assertEquals(true, out.get("replayed"));
        verify(planCommands, never()).ensureBackfillSchedule(anyLong(), any(), any());
        verifyNoInteractions(sets, sessions, summaries, planCommands);
    }

    @Test
    void 首次成功写入结果快照且标记replayed为false() {
        LocalDate today = LocalDate.now();
        when(plans.findSchedule(SCHEDULE_ID)).thenReturn(sched(today));
        when(plans.scheduleOwner(SCHEDULE_ID)).thenReturn(STUDENT_ID);
        when(plans.exerciseSets(SCHEDULE_ID)).thenReturn(Map.of());
        when(sessions.selectOne(any())).thenReturn(null);
        when(sessions.update(any(), any())).thenReturn(1);
        when(sets.selectOne(any())).thenReturn(null);
        when(sets.selectList(any())).thenReturn(List.of());
        when(sets.dayAggregate(eq(STUDENT_ID), any(), any()))
                .thenReturn(Map.of("doneSets", 1, "volumeKg", new BigDecimal("500.0")));
        when(plans.plannedSetsOnDate(STUDENT_ID, today)).thenReturn(1);
        when(summaries.selectOne(any())).thenReturn(null);
        when(summaries.insert(any(CheckinSummary.class))).thenReturn(1);

        Map<String, Object> out = service.submit(STUDENT_ID, submitDto(KEY));

        assertEquals(false, out.get("replayed"));
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> captor = ArgumentCaptor.forClass(Map.class);
        verify(idem).complete(eq(KEY), captor.capture());
        Map<String, Object> saved = captor.getValue();
        assertNotNull(saved.get("sessionId"));
        assertNotNull(saved.get("volumeKg"));
        assertNotNull(saved.get("executionRate"));
        verify(idem, never()).release(anyString());
    }

    @Test
    void 同一日课并发提交撞唯一索引返回40905并释放幂等键() {
        LocalDate today = LocalDate.now();
        when(plans.findSchedule(SCHEDULE_ID)).thenReturn(sched(today));
        when(plans.scheduleOwner(SCHEDULE_ID)).thenReturn(STUDENT_ID);
        when(plans.exerciseSets(SCHEDULE_ID)).thenReturn(Map.of());
        when(sessions.selectOne(any())).thenReturn(null);
        when(sessions.insert(any(TrainingSession.class))).thenThrow(new DuplicateKeyException("uq_session_schedule"));

        BizException e = assertThrows(BizException.class, () -> service.submit(STUDENT_ID, submitDto("race-key")));
        assertEquals(ErrorCode.STATE_CONFLICT, e.getErrorCode());
        assertTrue(e.getMessage().contains("正在提交中"));
        verify(idem).release("race-key");
        verify(sets, never()).insert(any(SetRecord.class));
        verify(events, never()).publish(any(DomainEvent.class));
    }

    private static ScheduleView sched(LocalDate date) {
        ScheduleView s = new ScheduleView();
        s.setScheduleId(SCHEDULE_ID);
        s.setPlanId(7001L);
        s.setTrainDate(date.toString());
        s.setScheduleStatus("CONFIRMED");
        return s;
    }

    private static CheckinSetDTO set(int no) {
        CheckinSetDTO s = new CheckinSetDTO();
        s.setSetNo(no);
        s.setWeightKg(BigDecimal.valueOf(50));
        s.setReps(10);
        s.setRpe(BigDecimal.valueOf(7));
        return s;
    }

    private static CheckinSubmitDTO submitDto(String key) {
        CheckinSubmitDTO dto = new CheckinSubmitDTO();
        dto.setScheduleId(SCHEDULE_ID);
        dto.setIdempotencyKey(key);
        dto.setSets(List.of(set(1)));
        return dto;
    }
}
