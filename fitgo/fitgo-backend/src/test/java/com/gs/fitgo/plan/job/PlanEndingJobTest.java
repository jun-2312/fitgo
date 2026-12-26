package com.gs.fitgo.plan.job;

import com.gs.fitgo.common.api.dto.RelationView;
import com.gs.fitgo.common.notify.NotifyService;
import com.gs.fitgo.plan.domain.TrainingPlan;
import com.gs.fitgo.plan.repository.PlanMapper;
import com.gs.fitgo.plan.repository.ScheduleMapper;
import com.gs.fitgo.relation.application.RelationQueryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.time.LocalDate;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** 计划结束提醒：只提醒服务中/待复盘（RS_04/RS_06）的关系，暂停与已解绑不打扰。 */
class PlanEndingJobTest {
    private static final long PLAN_ID = 555L;
    private static final long RELATION_ID = 9001L;
    private static final long COACH_ID = 2001L;
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 26);

    private ScheduleMapper schedules;
    private RelationQueryService relations;
    private NotifyService notify;
    private ValueOperations<String, String> ops;
    private PlanEndingJob job;

    @SuppressWarnings("unchecked")
    @BeforeEach
    void setUp() {
        schedules = mock(ScheduleMapper.class);
        relations = mock(RelationQueryService.class);
        notify = mock(NotifyService.class);
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        ops = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(ops);
        when(ops.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenReturn(true);
        job = new PlanEndingJob(mock(PlanMapper.class), schedules, relations, notify, redis);
    }

    private TrainingPlan plan() {
        TrainingPlan p = new TrainingPlan();
        p.setPlanId(PLAN_ID);
        p.setRelationId(RELATION_ID);
        p.setVersionNo(1);
        p.setTotalWeeks(4);
        p.setStatus("DISPATCHED");
        return p;
    }

    private RelationView relation(String status) {
        RelationView r = new RelationView();
        r.setRelationId(RELATION_ID);
        r.setStudentId(1001L);
        r.setCoachId(COACH_ID);
        r.setRelationStatus(status);
        return r;
    }

    @Test
    void 服务中关系计划结束后提醒教练复盘() {
        when(schedules.selectCount(any())).thenReturn(0L);
        when(relations.findById(RELATION_ID)).thenReturn(relation("RS_04"));

        job.checkOne(plan(), TODAY);

        verify(ops).setIfAbsent(eq("fitgo:job:plan-end:555"), eq("1"), any(Duration.class));
        verify(notify).pushTo(eq(COACH_ID), eq("PLAN_END"), contains("阶段复盘"));
    }

    @Test
    void 待复盘关系续约前仍提醒教练() {
        when(schedules.selectCount(any())).thenReturn(0L);
        when(relations.findById(RELATION_ID)).thenReturn(relation("RS_06"));

        job.checkOne(plan(), TODAY);

        verify(notify).pushTo(eq(COACH_ID), eq("PLAN_END"), anyString());
    }

    @Test
    void 暂停关系不提醒且不占用提醒键() {
        when(schedules.selectCount(any())).thenReturn(0L);
        when(relations.findById(RELATION_ID)).thenReturn(relation("RS_05"));

        job.checkOne(plan(), TODAY);

        verify(notify, never()).pushTo(anyLong(), anyString(), anyString());
        verify(ops, never()).setIfAbsent(anyString(), anyString(), any(Duration.class));
    }

    @Test
    void 已解绑关系不再提醒() {
        when(schedules.selectCount(any())).thenReturn(0L);
        when(relations.findById(RELATION_ID)).thenReturn(relation("RS_07"));

        job.checkOne(plan(), TODAY);

        verify(notify, never()).pushTo(anyLong(), anyString(), anyString());
        verify(ops, never()).setIfAbsent(anyString(), anyString(), any(Duration.class));
    }

    @Test
    void 计划仍有未来日课时不提醒() {
        when(schedules.selectCount(any())).thenReturn(3L);

        job.checkOne(plan(), TODAY);

        verify(relations, never()).findById(anyLong());
        verify(notify, never()).pushTo(anyLong(), anyString(), anyString());
    }

    @Test
    void 已提醒过不重复推送() {
        when(schedules.selectCount(any())).thenReturn(0L);
        when(relations.findById(RELATION_ID)).thenReturn(relation("RS_04"));
        when(ops.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenReturn(false);

        job.checkOne(plan(), TODAY);

        verify(notify, never()).pushTo(anyLong(), anyString(), anyString());
    }
}
