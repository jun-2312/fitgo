package com.gs.fitgo.common.util;

import com.gs.fitgo.common.api.dto.PauseIntervalView;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 暂停期统计口径（P0 第 4 条）：
 * <ul>
 *   <li>暂停开始当日与恢复当日整天都按「暂停日」处理（只要与暂停区间有交集即整日豁免）；</li>
 *   <li>暂停日不列入应练天数 / 计划组数分母，也不因「没打卡」中断连续天数或计为缺勤；</li>
 *   <li>暂停日学员若自行训练，仍计入实练组数、容量与出勤天数（做了就算，不因暂停被抹掉）。</li>
 * </ul>
 */
public final class PauseCalendar {
    private PauseCalendar() { }

    /** day 是否与任一暂停区间有交集（整日口径）。pauseEnd 为空表示仍在暂停，一直覆盖到今天及以后。 */
    public static boolean coversDay(List<PauseIntervalView> intervals, LocalDate day) {
        if (intervals == null || intervals.isEmpty() || day == null) return false;
        LocalDateTime dayStart = day.atStartOfDay();
        LocalDateTime dayEnd = day.plusDays(1).atStartOfDay();
        for (PauseIntervalView p : intervals) {
            if (p == null || p.getPauseStart() == null) continue;
            LocalDateTime start = p.getPauseStart();
            LocalDateTime end = p.getPauseEnd() == null ? LocalDateTime.MAX : p.getPauseEnd();
            if (start.isBefore(dayEnd) && end.isAfter(dayStart)) return true;
        }
        return false;
    }
}
