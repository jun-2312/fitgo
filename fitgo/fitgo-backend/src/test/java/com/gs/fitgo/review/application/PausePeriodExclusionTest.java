package com.gs.fitgo.review.application;

import com.gs.fitgo.checkin.application.CheckinQueryService;
import com.gs.fitgo.common.api.dto.AttendanceView;
import com.gs.fitgo.common.api.dto.DailySetStat;
import com.gs.fitgo.common.api.dto.DayMark;
import com.gs.fitgo.common.api.dto.MetricView;
import com.gs.fitgo.common.api.dto.PauseIntervalView;
import com.gs.fitgo.common.api.dto.PlanWindowStat;
import com.gs.fitgo.common.api.dto.RelationView;
import com.gs.fitgo.common.api.dto.ReportView;
import com.gs.fitgo.common.port.StudentDirectory;
import com.gs.fitgo.plan.application.PlanQueryService;
import com.gs.fitgo.plan.application.PlanQueryServiceImpl;
import com.gs.fitgo.plan.domain.DailySchedule;
import com.gs.fitgo.plan.domain.PlanExercise;
import com.gs.fitgo.plan.domain.TrainingPlan;
import com.gs.fitgo.plan.repository.ExerciseMapper;
import com.gs.fitgo.plan.repository.PlanMapper;
import com.gs.fitgo.plan.repository.ScheduleMapper;
import com.gs.fitgo.profile.application.ProfileQueryService;
import com.gs.fitgo.relation.application.RelationQueryService;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * P0 暂停期统计口径（建议规则，已在代码中落地）：
 * 暂停开始日与恢复日整天豁免——暂停期内的日课不计入应练天数 / 计划组数分母，也不算缺勤；
 * 暂停期没有打卡不打断连续打卡；学员暂停期自己训练的，仍计入实练与容量。
 */
class PausePeriodExclusionTest {
    private static final long REL = 9001L;
    private static final long STU = 7001L;
    private static final LocalDate TODAY = LocalDate.now();

    /** 覆盖「昨天 10:00 → 昨天 18:00」的暂停区间（按整日口径豁免昨天）。 */
    private static List<PauseIntervalView> pauseYesterday() {
        return List.of(new PauseIntervalView(TODAY.minusDays(1).atTime(10, 0), TODAY.minusDays(1).atTime(18, 0)));
    }

    private static DailySetStat done(LocalDate day, int sets) {
        DailySetStat s = new DailySetStat();
        s.setStatDate(day.toString());
        s.setSetsDone(sets);
        return s;
    }

    // ---------- 1) 计划窗口统计：暂停日的计划量不进入分母 ----------

    @Test
    void 窗口统计剔除暂停日的计划组数与应练天数() {
        PlanMapper plans = mock(PlanMapper.class);
        ScheduleMapper schedules = mock(ScheduleMapper.class);
        ExerciseMapper exercises = mock(ExerciseMapper.class);
        RelationQueryService relations = mock(RelationQueryService.class);
        PlanQueryServiceImpl service = new PlanQueryServiceImpl(plans, schedules, exercises, relations);

        TrainingPlan v1 = new TrainingPlan();
        v1.setPlanId(1L);
        v1.setRelationId(REL);
        v1.setVersionNo(1);
        v1.setStatus("DISPATCHED");
        when(plans.selectList(any())).thenReturn(List.of(v1));

        DailySchedule normal = new DailySchedule();
        normal.setScheduleId(101L);
        normal.setPlanId(1L);
        normal.setTrainDate(TODAY.minusDays(2));
        DailySchedule paused = new DailySchedule();
        paused.setScheduleId(102L);
        paused.setPlanId(1L);
        paused.setTrainDate(TODAY.minusDays(1));
        when(schedules.selectList(any())).thenReturn(List.of(normal, paused));

        PlanExercise chest = new PlanExercise();
        chest.setItemId(1L);
        chest.setScheduleId(101L);
        chest.setMuscleGroup("胸");
        chest.setSets(5);
        PlanExercise back = new PlanExercise();
        back.setItemId(2L);
        back.setScheduleId(102L);
        back.setMuscleGroup("背");
        back.setSets(4);
        when(exercises.selectList(any())).thenReturn(List.of(chest, back));
        when(relations.pauseIntervals(REL)).thenReturn(pauseYesterday());

        PlanWindowStat st = service.windowStat(REL, TODAY.minusDays(7), TODAY);

        assertEquals(5, st.getPlannedSets(), "暂停日的 4 组不应计入计划总组数");
        assertEquals(1, st.getPlannedDays(), "暂停日不应计入应练天数");
        assertFalse(st.getDailySets().containsKey(TODAY.minusDays(1).toString()));
        assertEquals(5, st.getDailySets().get(TODAY.minusDays(2).toString()));
        assertEquals(5, st.getMuscleSets().get("胸"));
        assertNull(st.getMuscleSets().get("背"), "暂停日的背肌计划量应整日剔除");
    }

    // ---------- 2) 出勤卡片：暂停日不计缺勤、状态 PAUSED、连续天数跨暂停顺延 ----------

    @Test
    void 出勤卡片暂停日豁免缺勤且不打断连续打卡() {
        CheckinQueryService checkins = mock(CheckinQueryService.class);
        PlanQueryService plans = mock(PlanQueryService.class);
        RelationQueryService relations = mock(RelationQueryService.class);
        ReviewQueryServiceImpl service = new ReviewQueryServiceImpl(checkins, mock(ProfileQueryService.class),
                relations, plans, mock(ReportFeedbackService.class), mock(StudentDirectory.class));

        PlanWindowStat stat = new PlanWindowStat();
        // 模拟真实 windowStat 已经剔除暂停日后的结果：应练今天 10 组
        Map<String, Integer> daily = new LinkedHashMap<>();
        daily.put(TODAY.toString(), 10);
        stat.setDailySets(daily);
        stat.setPlannedDays(1);
        stat.setPlannedSets(10);
        when(plans.windowStat(eq(REL), any(), any())).thenReturn(stat);
        when(relations.pauseIntervals(REL)).thenReturn(pauseYesterday());
        // 今天与前天都练了（昨天暂停没练）
        when(checkins.dailyStats(eq(STU), any(), any()))
                .thenReturn(List.of(done(TODAY, 10), done(TODAY.minusDays(2), 10)));
        when(checkins.lastCheckinDate(STU)).thenReturn(TODAY.toString());

        AttendanceView v = service.attendance(REL, STU, 28);

        assertEquals(1, v.getPlannedDays(), "暂停日不计入应练天数");
        assertEquals(0, v.getMissedDays(), "暂停日未打卡不算缺勤");
        assertEquals(2, v.getDoneDays(), "暂停期外的实练天数照常统计");
        assertEquals(2, v.getStreakDays(), "昨天暂停没练不算断签，连续天数应为今天+前天");
        DayMark yesterdayMark = v.getDays().stream()
                .filter(d -> TODAY.minusDays(1).toString().equals(d.getStatDate())).findFirst().orElseThrow();
        assertEquals("PAUSED", yesterdayMark.getState());
        assertTrue(v.getNote().contains("暂停期 1 天已豁免"), "说明文字应解释豁免口径：" + v.getNote());
    }

    // ---------- 3) 阶段报告：暂停日状态与指标说明 ----------

    @Test
    void 阶段报告把暂停日标为PAUSED并在说明中给出豁免天数() {
        CheckinQueryService checkins = mock(CheckinQueryService.class);
        ProfileQueryService profiles = mock(ProfileQueryService.class);
        RelationQueryService relations = mock(RelationQueryService.class);
        PlanQueryService plans = mock(PlanQueryService.class);
        ReportFeedbackService feedbacks = mock(ReportFeedbackService.class);
        StudentDirectory students = mock(StudentDirectory.class);
        ReviewQueryServiceImpl service = new ReviewQueryServiceImpl(checkins, profiles, relations, plans,
                feedbacks, students);

        RelationView rel = new RelationView();
        rel.setRelationId(REL);
        rel.setCycleNo(1);
        when(relations.findById(REL)).thenReturn(rel);
        when(relations.pauseIntervals(REL)).thenReturn(pauseYesterday());
        when(checkins.muscleStats(eq(STU), any(), any())).thenReturn(List.of());
        when(checkins.dailyStats(eq(STU), any(), any())).thenReturn(List.of(done(TODAY, 10)));
        when(plans.windowStat(eq(REL), any(), any())).thenReturn(new PlanWindowStat() {{
            setPlannedSets(10);
            setPlannedDays(1);
            setDailySets(new LinkedHashMap<>(Map.of(TODAY.toString(), 10)));
            setMuscleSets(new LinkedHashMap<>());
        }});
        when(feedbacks.list(REL, REL)).thenReturn(List.of());
        when(students.displayName(STU)).thenReturn("测试学员");

        ReportView v = service.report(REL, STU);

        DayMark pauseDay = v.getDays().stream()
                .filter(d -> TODAY.minusDays(1).toString().equals(d.getStatDate())).findFirst().orElseThrow();
        assertEquals("PAUSED", pauseDay.getState());
        assertEquals(0, pauseDay.getPlannedSets());
        MetricView rate = v.getMetrics().stream()
                .filter(m -> "executionRate".equals(m.getKey())).findFirst().orElseThrow();
        assertTrue(rate.getNote().contains("暂停期 1 天已从分母豁免"), rate.getNote());
        MetricView att = v.getMetrics().stream()
                .filter(m -> "attendance".equals(m.getKey())).findFirst().orElseThrow();
        assertTrue(att.getNote().contains("暂停期 1 天已从分母豁免"), att.getNote());
    }
}
