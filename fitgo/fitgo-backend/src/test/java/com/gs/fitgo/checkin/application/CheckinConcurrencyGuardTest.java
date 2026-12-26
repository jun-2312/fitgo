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
import com.gs.fitgo.common.audit.AuditLogger;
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

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * P0 打卡并发保护：删除组次、更新/删除会话均以「原状态/版本」为条件，
 * 影响行数为 0（已被并发提交或撤回改动）时统一报 40905，且不产生日课回退、汇总重算等副作用。
 */
class CheckinConcurrencyGuardTest {
    private static final long STUDENT_ID = 1001L;
    private static final long RECORD_ID = 8001L;
    private static final long SESSION_ID = 7001L;
    private static final long SCHEDULE_ID = 9001L;

    private CheckinMapper sets;
    private SessionMapper sessions;
    private SummaryMapper summaries;
    private PlanCommandService planCommands;
    private AuditLogger audit;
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
        planCommands = mock(PlanCommandService.class);
        audit = mock(AuditLogger.class);
        service = new CheckinCommandServiceImpl(sets, sessions, summaries, mock(PlanQueryService.class),
                planCommands, mock(IdempotencyGuard.class), mock(DomainEventPublisher.class),
                mock(PhotoService.class), audit);
    }

    private SetRecord record() {
        SetRecord r = new SetRecord();
        r.setRecordId(RECORD_ID);
        r.setSessionId(SESSION_ID);
        r.setStudentId(STUDENT_ID);
        r.setWeightKg(BigDecimal.valueOf(50));
        r.setReps(10);
        r.setOccurredAt(LocalDateTime.now());
        when(sets.selectById(RECORD_ID)).thenReturn(r);
        return r;
    }

    private TrainingSession session() {
        TrainingSession s = new TrainingSession();
        s.setSessionId(SESSION_ID);
        s.setScheduleId(SCHEDULE_ID);
        s.setStudentId(STUDENT_ID);
        s.setSessionStatus("DONE");
        s.setVersion(3);
        when(sessions.selectById(SESSION_ID)).thenReturn(s);
        return s;
    }

    @Test
    void 同组已被并发撤回时再撤回报40905且不触碰会话() {
        record();
        when(sets.delete(any())).thenReturn(0);

        BizException e = assertThrows(BizException.class, () -> service.removeSet(STUDENT_ID, RECORD_ID));
        assertEquals(ErrorCode.STATE_CONFLICT, e.getErrorCode());
        assertTrue(e.getMessage().contains("已被撤回"));
        // 只允许开头的会话查询（此时还未通过条件删除），不得有删除会话、回退日课或重算汇总等后续动作
        verify(sessions).selectById(SESSION_ID);
        verifyNoMoreInteractions(sessions);
        verifyNoInteractions(planCommands, summaries, audit);
    }

    @Test
    void 最后一组撤回时会话版本已变报40905且不回退日课() {
        record();
        session();
        when(sets.delete(any())).thenReturn(1);
        when(sets.selectList(any())).thenReturn(List.of());
        when(sessions.delete(any())).thenReturn(0);   // 并发提交已改动该会话

        BizException e = assertThrows(BizException.class, () -> service.removeSet(STUDENT_ID, RECORD_ID));
        assertEquals(ErrorCode.STATE_CONFLICT, e.getErrorCode());
        assertTrue(e.getMessage().contains("已被其他操作更新"));
        verify(planCommands, never()).revertToConfirmed(anyLong());
        verifyNoInteractions(summaries, audit);
    }

    @Test
    void 还有余组时会话更新版本已变报40905且不写汇总() {
        record();
        session();
        when(sets.delete(any())).thenReturn(1);
        SetRecord remain = new SetRecord();
        remain.setWeightKg(BigDecimal.valueOf(40));
        remain.setReps(10);
        when(sets.selectList(any())).thenReturn(List.of(remain));
        when(sessions.update(any(), any())).thenReturn(0);

        BizException e = assertThrows(BizException.class, () -> service.removeSet(STUDENT_ID, RECORD_ID));
        assertEquals(ErrorCode.STATE_CONFLICT, e.getErrorCode());
        verify(sessions, never()).delete(any());
        verify(planCommands, never()).revertToConfirmed(anyLong());
        verifyNoInteractions(summaries, audit);
    }

    @Test
    void 撤回成功时余组容量按版本条件写回并记录审计() {
        record();
        session();
        when(sets.delete(any())).thenReturn(1);
        SetRecord remain = new SetRecord();
        remain.setWeightKg(BigDecimal.valueOf(40));
        remain.setReps(10);
        when(sets.selectList(any())).thenReturn(List.of(remain));
        when(sessions.update(any(), any())).thenReturn(1);
        when(sets.dayAggregate(eq(STUDENT_ID), any(), any()))
                .thenReturn(java.util.Map.of("doneSets", 1, "volumeKg", new BigDecimal("400.0")));
        when(summaries.selectOne(any())).thenReturn(null);
        when(summaries.insert(any(CheckinSummary.class))).thenReturn(1);

        java.util.Map<String, Object> out = service.removeSet(STUDENT_ID, RECORD_ID);

        assertEquals(RECORD_ID, out.get("recordId"));
        assertNull(out.get("sessionRemoved"));
        verify(sessions).update(any(), any());
        verify(sessions, never()).delete(any());
        verify(planCommands, never()).revertToConfirmed(anyLong());
        verify(audit).log(eq(STUDENT_ID), eq("STUDENT"), eq("CHECKIN_DELETE"), eq("SET_RECORD"),
                eq(RECORD_ID), any(), any());
    }
}
