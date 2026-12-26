package com.gs.fitgo.admin.job;

import com.gs.fitgo.checkin.application.CheckinQueryService;
import com.gs.fitgo.common.api.dto.DailySetStat;
import com.gs.fitgo.common.api.dto.PauseIntervalView;
import com.gs.fitgo.common.api.dto.PlanVersionDTO;
import com.gs.fitgo.common.api.dto.RelationView;
import com.gs.fitgo.common.notify.NotifyService;
import com.gs.fitgo.common.port.StudentDirectory;
import com.gs.fitgo.plan.application.PlanQueryService;
import com.gs.fitgo.relation.application.RelationQueryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** 教练端主动提醒：断练、久未派计划、长期暂停；状态不匹配/已提醒过不重复发。 */
class CoachReminderJobTest {
    private static final long REL_ID = 9001L;
    private static final long COACH_ID = 2001L;
    private static final long STUDENT_ID = 1001L;
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 27);

    private RelationQueryService relations;
    private PlanQueryService plans;
    private CheckinQueryService checkins;
    private StudentDirectory students;
    private NotifyService notify;
    private ValueOperations<String, String> ops;
    private CoachReminderJob job;

    @SuppressWarnings("unchecked")
    @BeforeEach
    void setUp() {
        relations = mock(RelationQueryService.class);
        plans = mock(PlanQueryService.class);
        checkins = mock(CheckinQueryService.class);
        students = mock(StudentDirectory.class);
        notify = mock(NotifyService.class);
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        ops = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(ops);
        when(ops.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenReturn(true);
        when(students.displayName(STUDENT_ID)).thenReturn("林小满");
        job = new CoachReminderJob(relations, plans, checkins, students, notify, redis, 3, 2, 7);
    }

    private RelationView relation(String status, LocalDateTime startedAt) {
        RelationView r = new RelationView();
        r.setRelationId(REL_ID);
        r.setCoachId(COACH_ID);
        r.setStudentId(STUDENT_ID);
        r.setRelationStatus(status);
        r.setStartedAt(startedAt == null ? "" : startedAt.toString());
        return r;
    }

    private PlanVersionDTO version(String status) {
        PlanVersionDTO v = new PlanVersionDTO();
        v.setStatus(status);
        return v;
    }

    @Test
    void 服务中已派计划但连续N天无打卡提醒教练() {
        RelationView r = relation("RS_04", LocalDateTime.now().minusDays(20));
        when(plans.versions(REL_ID)).thenReturn(List.of(version("DISPATCHED")));
        when(checkins.dailyStats(eq(STUDENT_ID), any(), any())).thenReturn(List.of());
        when(checkins.lastCheckinDate(STUDENT_ID)).thenReturn("2026-12-20");

        job.remindOne(r, TODAY, LocalDateTime.now());

        verify(notify).pushTo(eq(COACH_ID), eq("COACH_REMIND"), contains("连续 3 天未打卡"));
        verify(ops).setIfAbsent(startsWith("fitgo:job:coach-remind:idle:" + REL_ID + ":"), eq("1"), any(Duration.class));
    }

    @Test
    void 近N天有打卡记录则不误报断练() {
        RelationView r = relation("RS_04", LocalDateTime.now().minusDays(20));
        when(plans.versions(REL_ID)).thenReturn(List.of(version("DISPATCHED")));
        DailySetStat s = new DailySetStat();
        s.setSetsDone(12);
        when(checkins.dailyStats(eq(STUDENT_ID), any(), any())).thenReturn(List.of(s));

        job.remindOne(r, TODAY, LocalDateTime.now());

        verifyNoInteractions(notify);
    }

    @Test
    void 今日已提醒过不重复推送() {
        RelationView r = relation("RS_04", LocalDateTime.now().minusDays(20));
        when(plans.versions(REL_ID)).thenReturn(List.of(version("DISPATCHED")));
        when(checkins.dailyStats(eq(STUDENT_ID), any(), any())).thenReturn(List.of());
        when(ops.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenReturn(false);

        job.remindOne(r, TODAY, LocalDateTime.now());

        verifyNoInteractions(notify);
    }

    @Test
    void 确认超过N天仍无任何版本计划提醒派发() {
        RelationView r = relation("RS_04", LocalDateTime.now().minusDays(4));
        when(plans.versions(REL_ID)).thenReturn(List.of());

        job.remindOne(r, TODAY, LocalDateTime.now());

        verify(notify).pushTo(eq(COACH_ID), eq("COACH_REMIND"), contains("还没有派发任何训练计划"));
    }

    @Test
    void 刚确认一天的新关系不催派计划() {
        RelationView r = relation("RS_04", LocalDateTime.now().minusHours(12));
        when(plans.versions(REL_ID)).thenReturn(List.of());

        job.remindOne(r, TODAY, LocalDateTime.now());

        verifyNoInteractions(notify);
    }

    @Test
    void 暂停超过N天提醒教练确认恢复或解绑() {
        RelationView r = relation("RS_05", LocalDateTime.now().minusDays(30));
        when(plans.versions(REL_ID)).thenReturn(List.of(version("DISPATCHED")));
        when(relations.pauseIntervals(REL_ID)).thenReturn(List.of(
                new PauseIntervalView(LocalDateTime.now().minusDays(10), null)));

        job.remindOne(r, TODAY, LocalDateTime.now());

        verify(notify).pushTo(eq(COACH_ID), eq("COACH_REMIND"), contains("已暂停"));
    }

    @Test
    void 暂停已恢复的历史区间不触发提醒且已解绑关系不提醒() {
        RelationView paused = relation("RS_05", LocalDateTime.now().minusDays(30));
        when(plans.versions(REL_ID)).thenReturn(List.of(version("DISPATCHED")));
        when(relations.pauseIntervals(REL_ID)).thenReturn(List.of(
                new PauseIntervalView(LocalDateTime.now().minusDays(20), LocalDateTime.now().minusDays(15))));
        job.remindOne(paused, TODAY, LocalDateTime.now());
        verifyNoInteractions(notify);

        RelationView ended = relation("RS_07", LocalDateTime.now().minusDays(30));
        job.remindOne(ended, TODAY, LocalDateTime.now());
        verifyNoInteractions(notify);
    }

    @Test
    void 定时扫描只拉取服务中暂停与复盘三类关系() {
        when(relations.listByStatus(List.of("RS_04", "RS_05", "RS_06"))).thenReturn(List.of());
        job.remind();
        verify(relations).listByStatus(List.of("RS_04", "RS_05", "RS_06"));
        verifyNoInteractions(notify);
    }
}
