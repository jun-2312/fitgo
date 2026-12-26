package com.gs.fitgo.checkin.application;

import com.gs.fitgo.checkin.repository.CheckinMapper;
import com.gs.fitgo.checkin.repository.SummaryMapper;
import com.gs.fitgo.common.api.dto.ExerciseProgressPoint;
import com.gs.fitgo.common.photo.PhotoService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/** 动作进步曲线：窗口天数夹紧到 7~180，窗口起点为 N 天前的 0 点，无学员直接返回空。 */
class CheckinExerciseProgressTest {

    private static final long STUDENT = 2001L;

    private CheckinQueryServiceImpl service(SummaryMapper summaries, CheckinMapper sets) {
        return new CheckinQueryServiceImpl(summaries, sets, mock(PhotoService.class));
    }

    @Test
    void 默认窗口56天与非法天数都会被夹到合法范围() {
        SummaryMapper summaries = mock(SummaryMapper.class);
        CheckinMapper sets = mock(CheckinMapper.class);
        CheckinQueryServiceImpl svc = service(summaries, sets);
        when(sets.exerciseProgress(eq(STUDENT), any())).thenReturn(List.of());

        svc.exerciseProgress(STUDENT, 56);
        verify(sets).exerciseProgress(STUDENT, LocalDate.now().minusDays(55).atStartOfDay());

        svc.exerciseProgress(STUDENT, 1);          // 下限 7 天
        verify(sets).exerciseProgress(STUDENT, LocalDate.now().minusDays(6).atStartOfDay());

        svc.exerciseProgress(STUDENT, 9999);       // 上限 180 天
        verify(sets).exerciseProgress(STUDENT, LocalDate.now().minusDays(179).atStartOfDay());
    }

    @Test
    void 返回各动作各天的最大重量与容量() {
        SummaryMapper summaries = mock(SummaryMapper.class);
        CheckinMapper sets = mock(CheckinMapper.class);
        CheckinQueryServiceImpl svc = service(summaries, sets);
        ExerciseProgressPoint p = new ExerciseProgressPoint();
        p.setStatDate("2026-12-20");
        p.setExerciseName("杠铃深蹲");
        p.setMaxWeightKg(new BigDecimal("100.0"));
        p.setVolumeKg(new BigDecimal("2400.0"));
        p.setSetsDone(4);
        p.setTopReps(8);
        when(sets.exerciseProgress(eq(STUDENT), any())).thenReturn(List.of(p));

        List<ExerciseProgressPoint> out = svc.exerciseProgress(STUDENT, 28);

        assertEquals(1, out.size());
        assertEquals("杠铃深蹲", out.get(0).getExerciseName());
        assertEquals(new BigDecimal("100.0"), out.get(0).getMaxWeightKg());
        assertEquals(4, out.get(0).getSetsDone());
    }

    @Test
    void 学员为空时不查库() {
        CheckinMapper sets = mock(CheckinMapper.class);
        assertTrue(service(mock(SummaryMapper.class), sets).exerciseProgress(null, 28).isEmpty());
        verifyNoInteractions(sets);
    }
}
