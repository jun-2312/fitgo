package com.gs.fitgo.review.application;

import com.gs.fitgo.checkin.application.CheckinQueryService;
import com.gs.fitgo.common.api.dto.AttendanceView;
import com.gs.fitgo.common.api.dto.DailySetStat;
import com.gs.fitgo.common.api.dto.DayMark;
import com.gs.fitgo.common.api.dto.PlanWindowStat;
import com.gs.fitgo.common.port.StudentDirectory;
import com.gs.fitgo.plan.application.PlanQueryService;
import com.gs.fitgo.profile.application.ProfileQueryService;
import com.gs.fitgo.relation.application.RelationQueryService;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** 学员端阶段报告与教练端出勤卡片共用一套日历口径：自然周对齐（周一～周日），未来补 FUTURE 空格。 */
class AttendanceWindowAlignTest {

    private static final long REL = 9001L;
    private static final long STU = 7001L;

    private ReviewQueryServiceImpl service(CheckinQueryService checkins, PlanQueryService plans,
                                           StudentDirectory students) {
        return new ReviewQueryServiceImpl(checkins, mock(ProfileQueryService.class),
                mock(RelationQueryService.class), plans, mock(ReportFeedbackService.class), students);
    }

    @Test
    void 出勤日历按自然周对齐到周一且未来日期为未到空格() {
        CheckinQueryService checkins = mock(CheckinQueryService.class);
        PlanQueryService plans = mock(PlanQueryService.class);
        StudentDirectory students = mock(StudentDirectory.class);
        when(students.displayName(STU)).thenReturn("龙纹章");
        when(checkins.dailyStats(eq(STU), any(), any())).thenReturn(List.of());
        when(checkins.lastCheckinDate(STU)).thenReturn(null);
        PlanWindowStat stat = new PlanWindowStat();
        stat.setPlannedSets(0);
        stat.setPlannedDays(0);
        stat.setDailySets(new LinkedHashMap<>());
        when(plans.windowStat(eq(REL), any(), any())).thenReturn(stat);

        AttendanceView v = service(checkins, plans, students).attendance(REL, STU, 28);

        LocalDate today = LocalDate.now();
        LocalDate monday = today.with(DayOfWeek.MONDAY);
        assertEquals(28, v.getDays().size());
        assertEquals(monday.minusWeeks(3), LocalDate.parse(v.getDays().get(0).getStatDate()));
        assertEquals(DayOfWeek.MONDAY, LocalDate.parse(v.getDays().get(0).getStatDate()).getDayOfWeek());
        assertEquals(monday.plusDays(6), LocalDate.parse(v.getDays().get(27).getStatDate()));
        for (DayMark d : v.getDays()) {
            assertEquals(LocalDate.parse(d.getStatDate()).isAfter(today), "FUTURE".equals(d.getState()),
                    "未来日期应为未到空格: " + d.getStatDate());
        }
        assertEquals(0, v.getPlannedDays());
        assertEquals(0, v.getDoneDays());
    }

    @Test
    void 今天已打卡时今天计入实练且未来排课不计入应练() {
        LocalDate today = LocalDate.now();
        LocalDate monday = today.with(DayOfWeek.MONDAY);
        CheckinQueryService checkins = mock(CheckinQueryService.class);
        PlanQueryService plans = mock(PlanQueryService.class);
        StudentDirectory students = mock(StudentDirectory.class);
        when(students.displayName(STU)).thenReturn("龙纹章");
        DailySetStat done = new DailySetStat();
        done.setStatDate(today.toString());
        done.setSetsDone(10);
        when(checkins.dailyStats(eq(STU), any(), any())).thenReturn(List.of(done));
        when(checkins.lastCheckinDate(STU)).thenReturn(today.toString());

        PlanWindowStat stat = new PlanWindowStat();
        Map<String, Integer> daily = new LinkedHashMap<>();
        daily.put(today.toString(), 10);
        // 周日排课：只有当周日还在今天之后时才是"未来排课"，不能算进应练
        if (monday.plusDays(6).isAfter(today)) daily.put(monday.plusDays(6).toString(), 10);
        stat.setDailySets(daily);
        stat.setPlannedDays(1);
        stat.setPlannedSets(10);
        when(plans.windowStat(eq(REL), any(), any())).thenReturn(stat);

        AttendanceView v = service(checkins, plans, students).attendance(REL, STU, 28);

        DayMark todayMark = v.getDays().stream()
                .filter(d -> today.toString().equals(d.getStatDate())).findFirst().orElseThrow();
        assertNotEquals("FUTURE", todayMark.getState());
        assertEquals(10, todayMark.getDoneSets());
        assertEquals(1, v.getDoneDays());
        assertEquals(1, v.getPlannedDays());

        DayMark sunday = v.getDays().stream()
                .filter(d -> monday.plusDays(6).toString().equals(d.getStatDate())).findFirst().orElseThrow();
        if (monday.plusDays(6).isAfter(today)) assertEquals("FUTURE", sunday.getState());
    }
}
