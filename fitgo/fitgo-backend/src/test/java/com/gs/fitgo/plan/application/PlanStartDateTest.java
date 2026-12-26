package com.gs.fitgo.plan.application;

import com.gs.fitgo.common.api.dto.PlanDraftDTO;
import com.gs.fitgo.common.api.dto.PlanWeekDTO;
import com.gs.fitgo.common.api.dto.RelationView;
import com.gs.fitgo.common.notify.NotifyService;
import com.gs.fitgo.plan.domain.DailySchedule;
import com.gs.fitgo.plan.domain.PlanExercise;
import com.gs.fitgo.plan.domain.TrainingPlan;
import com.gs.fitgo.plan.repository.ExerciseMapper;
import com.gs.fitgo.plan.repository.PlanMapper;
import com.gs.fitgo.plan.repository.ScheduleMapper;
import com.gs.fitgo.relation.application.RelationQueryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** 开局日期回归：第 1 周开局日之前的星期几不可排课，不生成日课；第 2 周起恢复整周可选。 */
class PlanStartDateTest {
    private PlanMapper plans;
    private ScheduleMapper schedules;
    private ExerciseMapper exercises;
    private PlanCommandServiceImpl service;

    @BeforeEach
    void setUp() {
        plans = mock(PlanMapper.class);
        schedules = mock(ScheduleMapper.class);
        exercises = mock(ExerciseMapper.class);
        RelationQueryService relations = mock(RelationQueryService.class);
        when(plans.selectList(any())).thenReturn(new ArrayList<TrainingPlan>());
        RelationView r = new RelationView();
        r.setRelationId(1L);
        r.setStudentId(1001L);
        r.setCoachId(2001L);
        r.setRelationStatus("RS_04");
        when(relations.findById(1L)).thenReturn(r);
        service = new PlanCommandServiceImpl(plans, schedules, exercises, relations, mock(NotifyService.class));
    }

    @Test
    void 第1周只排开局日及之后第2周整周可选() {
        LocalDate today = LocalDate.now();
        int firstSelectable = today.getDayOfWeek().getValue();

        PlanDraftDTO dto = new PlanDraftDTO();
        dto.setRelationId(1L);
        dto.setTotalWeeks(2);
        dto.setStartDate(today.toString());
        PlanWeekDTO wk = new PlanWeekDTO();
        wk.setWeekNo(1);
        wk.setTrainingDays(List.of(1, 2, 3, 4, 5, 6, 7));
        List<Map<String, Object>> items = new ArrayList<>();
        for (int d = 1; d <= 7; d++) {
            Map<String, Object> it = new LinkedHashMap<>();
            it.put("dayNo", d);
            it.put("exerciseName", "卧推");
            it.put("muscleGroup", "胸");
            items.add(it);
        }
        wk.setItems(items);
        dto.setWeeks(List.of(wk));

        Map<String, Object> out = service.createDraft(2001L, dto);

        ArgumentCaptor<DailySchedule> cap = ArgumentCaptor.forClass(DailySchedule.class);
        verify(schedules, atLeastOnce()).insert(cap.capture());
        List<DailySchedule> rows = cap.getAllValues();
        int expectedWeek1 = 8 - firstSelectable;
        assertEquals(expectedWeek1 + 7, rows.size(), "第 1 周应只保留开局日及之后的日子，第 2 周整周 7 天");
        assertEquals(expectedWeek1 + 7, out.get("scheduleCount"));
        DailySchedule first = rows.get(0);
        assertEquals(today, first.getTrainDate(), "第 1 周第一节日课就落在开局日当天");
        assertEquals(firstSelectable, first.getDayNo());
        assertEquals(1, first.getWeekNo());
        // 第 2 周从下周一开始，与开局日所在自然周对齐
        DailySchedule wk2mon = rows.stream().filter(x -> x.getWeekNo() == 2 && x.getDayNo() == 1).findFirst().orElseThrow();
        assertEquals(today.with(java.time.DayOfWeek.MONDAY).plusWeeks(1), wk2mon.getTrainDate());
        assertTrue(rows.stream().filter(x -> x.getWeekNo() == 1).noneMatch(x -> x.getDayNo() < firstSelectable));
        // 日课都写入了动作
        verify(exercises, atLeastOnce()).insert(any(PlanExercise.class));
        ArgumentCaptor<TrainingPlan> pcap = ArgumentCaptor.forClass(TrainingPlan.class);
        ArgumentCaptor<PlanExercise> ecap = ArgumentCaptor.forClass(PlanExercise.class);
        verify(plans).insert(pcap.capture());
        assertEquals(today, pcap.getValue().getStartDate());
        assertEquals(expectedWeek1, pcap.getValue().getWeeklyDays());
    }

    @Test
    void 第1周只剩开局日之前的星期时拒绝创建() {
        LocalDate today = LocalDate.now();
        assumeNotMonday(today);
        PlanDraftDTO dto = new PlanDraftDTO();
        dto.setRelationId(1L);
        dto.setTotalWeeks(1);
        dto.setStartDate(today.toString());
        PlanWeekDTO wk = new PlanWeekDTO();
        wk.setWeekNo(1);
        wk.setTrainingDays(List.of(1));
        wk.setItems(List.of());
        dto.setWeeks(List.of(wk));
        Exception e = assertThrows(RuntimeException.class, () -> service.createDraft(2001L, dto));
        assertTrue(e.getMessage().contains("开始日之前") || e.getMessage().contains("至少安排"));
        verify(schedules, never()).insert(any(DailySchedule.class));
    }

    private static void assumeNotMonday(LocalDate d) {
        org.junit.jupiter.api.Assumptions.assumeTrue(d.getDayOfWeek().getValue() > 1, "周一没有「开局日之前」的日子");
    }
}
