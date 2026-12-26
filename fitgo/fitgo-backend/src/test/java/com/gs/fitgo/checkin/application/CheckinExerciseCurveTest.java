package com.gs.fitgo.checkin.application;

import com.gs.fitgo.checkin.repository.CheckinMapper;
import com.gs.fitgo.checkin.repository.SummaryMapper;
import com.gs.fitgo.common.api.dto.ExerciseCurvePoint;
import com.gs.fitgo.common.api.dto.ExerciseCurveView;
import com.gs.fitgo.common.api.dto.LastPerformanceSetRow;
import com.gs.fitgo.common.api.dto.LastPerformanceView;
import com.gs.fitgo.common.photo.PhotoService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/** 成绩进步曲线（估算 1RM，1~10 次上限）与打卡页「上次成绩」组装口径。 */
class CheckinExerciseCurveTest {

    private static final long STUDENT = 2001L;

    private CheckinQueryServiceImpl service(CheckinMapper sets) {
        return new CheckinQueryServiceImpl(mock(SummaryMapper.class), sets, mock(PhotoService.class));
    }

    private static ExerciseCurvePoint point(String date, String exercise, String e1rm, String weight, int reps) {
        ExerciseCurvePoint p = new ExerciseCurvePoint();
        p.setStatDate(date);
        p.setExerciseName(exercise);
        p.setE1rmKg(new BigDecimal(e1rm));
        p.setWeightKg(new BigDecimal(weight));
        p.setReps(reps);
        return p;
    }

    private static LastPerformanceSetRow row(String exercise, String date, int setNo, String weight, int reps) {
        LastPerformanceSetRow r = new LastPerformanceSetRow();
        r.setExerciseName(exercise);
        r.setStatDate(date);
        r.setSetNo(setNo);
        r.setWeightKg(new BigDecimal(weight));
        r.setReps(reps);
        return r;
    }

    @Test
    void 曲线按动作分组并给出首次最近最佳与并列时更早达成() {
        CheckinMapper sets = mock(CheckinMapper.class);
        when(sets.exerciseCurvePoints(eq(STUDENT), any(), eq(10))).thenReturn(List.of(
                point("2026-12-15", "杠铃深蹲", "90.0", "72.5", 7),
                point("2026-12-01", "杠铃深蹲", "80.0", "60.0", 10),
                point("2026-12-08", "杠铃深蹲", "90.0", "67.5", 10),
                point("2026-12-10", "杠铃卧推", "60.0", "50.0", 6)
        ));

        ExerciseCurveView view = service(sets).exerciseCurve(STUDENT, 84);

        assertEquals(10, view.getRepCap());
        assertEquals(84, view.getWindowDays());
        assertEquals(2, view.getTotalExercises());
        assertEquals("杠铃深蹲", view.getExercises().get(0).getExerciseName());   // 最近日期更晚排前
        var squat = view.getExercises().get(0);
        assertEquals(3, squat.getSessions());
        assertEquals("2026-12-01", squat.getFirst().getStatDate());
        assertEquals("2026-12-15", squat.getLatest().getStatDate());
        assertEquals("2026-12-08", squat.getBest().getStatDate());               // 并列 90.0 保留更早
        assertEquals("90.0", squat.getBest().getE1rmKg().toPlainString());
        assertEquals(3, squat.getPoints().size());
        assertEquals("2026-12-01", squat.getPoints().get(0).getStatDate());      // 点按日期升序
        assertEquals("2026-12-15", squat.getPoints().get(2).getStatDate());
        var bench = view.getExercises().get(1);
        assertEquals("杠铃卧推", bench.getExerciseName());
        assertEquals("60.0", bench.getBest().getE1rmKg().toPlainString());
    }

    @Test
    void 窗口天数夹紧为14到180并固定传入10次上限() {
        CheckinMapper sets = mock(CheckinMapper.class);
        when(sets.exerciseCurvePoints(eq(STUDENT), any(), anyInt())).thenReturn(List.of());
        CheckinQueryServiceImpl svc = service(sets);

        svc.exerciseCurve(STUDENT, 1);
        verify(sets).exerciseCurvePoints(STUDENT, LocalDate.now().minusDays(13).atStartOfDay(), 10);

        ExerciseCurveView wide = svc.exerciseCurve(STUDENT, 9999);
        verify(sets).exerciseCurvePoints(STUDENT, LocalDate.now().minusDays(179).atStartOfDay(), 10);
        assertEquals(180, wide.getWindowDays());
        assertEquals(0, wide.getTotalExercises());
    }

    @Test
    void 空学员与空结果返回空曲线且不查库() {
        CheckinMapper sets = mock(CheckinMapper.class);
        ExerciseCurveView none = service(sets).exerciseCurve(null, 84);
        assertEquals(0, none.getTotalExercises());
        assertTrue(none.getExercises().isEmpty());
        assertEquals(10, none.getRepCap());
        verifyNoInteractions(sets);

        when(sets.exerciseCurvePoints(eq(STUDENT), any(), eq(10))).thenReturn(List.of());
        ExerciseCurveView empty = service(sets).exerciseCurve(STUDENT, 84);
        assertTrue(empty.getExercises().isEmpty());
        assertEquals(0, empty.getTotalExercises());
    }

    @Test
    void 上次成绩清洗动作名去重并组装逐组记录() {
        CheckinMapper sets = mock(CheckinMapper.class);
        when(sets.lastPerformanceSets(eq(STUDENT), any(), eq(List.of("杠铃深蹲", "杠铃卧推")))).thenReturn(List.of(
                row("杠铃深蹲", "2026-12-20", 2, "65.0", 8),
                row("杠铃深蹲", "2026-12-20", 1, "60.0", 10),
                row("杠铃卧推", "2026-12-18", 1, "40.0", 10)
        ));

        List<LastPerformanceView> out = service(sets).lastPerformance(STUDENT,
                Arrays.asList(" 杠铃深蹲 ", "杠铃深蹲", "", "杠铃卧推"));

        assertEquals(2, out.size());
        LastPerformanceView squat = out.get(0);
        assertEquals("杠铃深蹲", squat.getExerciseName());
        assertEquals("2026-12-20", squat.getStatDate());
        assertEquals(2, squat.getSets().size());
        assertEquals(1, squat.getSets().get(0).getSetNo());                       // 按组号升序
        assertEquals("60.0", squat.getSets().get(0).getWeightKg().toPlainString());
        assertEquals(10, squat.getSets().get(0).getReps());
        assertEquals(2, squat.getSets().get(1).getSetNo());
        verify(sets).lastPerformanceSets(eq(STUDENT), eq(LocalDate.now().atStartOfDay()),
                eq(List.of("杠铃深蹲", "杠铃卧推")));
    }

    @Test
    void 上次成绩最多查询12个动作且空名单不查库() {
        CheckinMapper sets = mock(CheckinMapper.class);
        CheckinQueryServiceImpl svc = service(sets);
        assertTrue(svc.lastPerformance(STUDENT, List.of()).isEmpty());
        assertTrue(svc.lastPerformance(null, List.of("杠铃深蹲")).isEmpty());
        verifyNoInteractions(sets);

        List<String> names = new ArrayList<>();
        for (int i = 1; i <= 15; i++) names.add("动作" + i);
        when(sets.lastPerformanceSets(eq(STUDENT), any(), anyList())).thenReturn(List.of());
        svc.lastPerformance(STUDENT, names);
        verify(sets).lastPerformanceSets(eq(STUDENT), eq(LocalDate.now().atStartOfDay()),
                eq(names.subList(0, 12)));
    }
}
