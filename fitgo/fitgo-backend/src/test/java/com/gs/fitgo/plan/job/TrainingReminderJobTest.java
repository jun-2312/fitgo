package com.gs.fitgo.plan.job;

import com.gs.fitgo.common.api.dto.RelationView;
import com.gs.fitgo.common.notify.NotifyService;
import com.gs.fitgo.plan.domain.DailySchedule;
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

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** 训练提醒任务：只服务中（RS_04）的关系才提醒，暂停/复盘/解绑不催且不占用当日去重键。 */
class TrainingReminderJobTest {
    private static final long SCHEDULE_ID = 777L;
    private static final long PLAN_ID = 555L;
    private static final long RELATION_ID = 9001L;
    private static final long STUDENT_ID = 1001L;
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 26);

    private PlanMapper plans;
    private RelationQueryService relations;
    private NotifyService notify;
    private ValueOperations<String, String> ops;
    private TrainingReminderJob job;

    @SuppressWarnings("unchecked")
    @BeforeEach
    void setUp() {
        plans = mock(PlanMapper.class);
        relations = mock(RelationQueryService.class);
        notify = mock(NotifyService.class);
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        ops = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(ops);
        when(ops.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenReturn(true);
        job = new TrainingReminderJob(mock(ScheduleMapper.class), plans, relations, notify, redis);
    }

    private DailySchedule schedule(String status) {
        DailySchedule s = new DailySchedule();
        s.setScheduleId(SCHEDULE_ID);
        s.setPlanId(PLAN_ID);
        s.setTrainDate(TODAY);
        s.setScheduleStatus(status);
        return s;
    }

    private TrainingPlan plan(String status) {
        TrainingPlan p = new TrainingPlan();
        p.setPlanId(PLAN_ID);
        p.setRelationId(RELATION_ID);
        p.setStatus(status);
        return p;
    }

    private RelationView relation(String status) {
        RelationView r = new RelationView();
        r.setRelationId(RELATION_ID);
        r.setStudentId(STUDENT_ID);
        r.setCoachId(2001L);
        r.setRelationStatus(status);
        return r;
    }

    @Test
    void 服务中且已确认的计划到点推送训练提醒() {
        when(plans.selectById(PLAN_ID)).thenReturn(plan("DISPATCHED"));
        when(relations.findById(RELATION_ID)).thenReturn(relation("RS_04"));

        job.remindOne(schedule("CONFIRMED"), TODAY);

        verify(ops).setIfAbsent(eq("fitgo:job:train-remind:777:2026-12-26"), eq("1"), any(Duration.class));
        verify(notify).pushTo(eq(STUDENT_ID), eq("TRAIN_REMIND"), contains("练完记得逐组打卡"));
    }

    @Test
    void 暂停关系不提醒且不占用当日去重键() {
        when(plans.selectById(PLAN_ID)).thenReturn(plan("DISPATCHED"));
        when(relations.findById(RELATION_ID)).thenReturn(relation("RS_05"));

        job.remindOne(schedule("CONFIRMED"), TODAY);

        verify(notify, never()).pushTo(anyLong(), anyString(), anyString());
        // 关键：暂停当天不写去重键，否则恢复后当天仍收不到提醒
        verify(ops, never()).setIfAbsent(anyString(), anyString(), any(Duration.class));
    }

    @Test
    void 周期复盘与已解绑的关系都不再提醒() {
        when(plans.selectById(PLAN_ID)).thenReturn(plan("DISPATCHED"));
        for (String status : new String[]{"RS_06", "RS_07", "RS_02"}) {
            when(relations.findById(RELATION_ID)).thenReturn(relation(status));
            job.remindOne(schedule("CONFIRMED"), TODAY);
        }
        verify(notify, never()).pushTo(anyLong(), anyString(), anyString());
        verify(ops, never()).setIfAbsent(anyString(), anyString(), any(Duration.class));
    }

    @Test
    void 同日已提醒过不重复推送() {
        when(plans.selectById(PLAN_ID)).thenReturn(plan("DISPATCHED"));
        when(relations.findById(RELATION_ID)).thenReturn(relation("RS_04"));
        when(ops.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenReturn(false);

        job.remindOne(schedule("CONFIRMED"), TODAY);

        verify(notify, never()).pushTo(anyLong(), anyString(), anyString());
    }

    @Test
    void 未派发计划不提醒也不占用去重键() {
        when(plans.selectById(PLAN_ID)).thenReturn(plan("CONFIRMED"));

        assertDoesNotThrow(() -> job.remindOne(schedule("PENDING"), TODAY));

        verify(notify, never()).pushTo(anyLong(), anyString(), anyString());
        verify(ops, never()).setIfAbsent(anyString(), anyString(), any(Duration.class));
    }
}
