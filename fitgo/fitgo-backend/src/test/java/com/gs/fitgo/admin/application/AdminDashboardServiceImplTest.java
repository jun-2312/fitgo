package com.gs.fitgo.admin.application;

import com.gs.fitgo.admin.repository.AdminDashboardMapper;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** 运营看板：状态分组求和、近 7 日趋势补齐零值日期、完课率与除零保护。 */
class AdminDashboardServiceImplTest {

    private AdminDashboardMapper mapper;
    private AdminQueryService adminQuery;

    private AdminDashboardServiceImpl service() {
        mapper = mock(AdminDashboardMapper.class);
        adminQuery = mock(AdminQueryService.class);
        return new AdminDashboardServiceImpl(mapper, adminQuery);
    }

    @Test
    void 关系与调休状态按口径汇总() {
        AdminDashboardServiceImpl svc = service();
        when(mapper.studentStats()).thenReturn(map("total", 12L, "normal", 11L));
        Map<String, Object> ov = new LinkedHashMap<>();
        ov.put("totalCoaches", 3L);
        when(adminQuery.overview()).thenReturn(ov);
        when(mapper.relationStatusCounts()).thenReturn(List.of(
                row("status", "RS_04", "cnt", 2L), row("status", "RS_06", "cnt", 1L),
                row("status", "RS_02", "cnt", 3L), row("status", "RS_07", "cnt", 4L)));
        when(mapper.adjustStatusCounts()).thenReturn(List.of(
                row("status", "PENDING", "cnt", 2L), row("status", "APPROVED", "cnt", 5L)));
        when(mapper.windowPlannedSets(any(), any())).thenReturn(map("plannedSets", 100L));
        when(mapper.windowDoneSets(any(), any())).thenReturn(map("doneSets", 75L));
        when(mapper.dailyTrend(any(), any())).thenReturn(List.of());
        when(mapper.dailyPlanned(any(), any())).thenReturn(List.of());
        when(mapper.coachLoad()).thenReturn(List.of());

        Map<String, Object> d = svc.dashboard();

        assertEquals(12L, d.get("studentTotal"));
        assertEquals(11L, d.get("studentNormal"));
        assertSame(ov, d.get("coaches"));

        @SuppressWarnings("unchecked")
        Map<String, Object> rel = (Map<String, Object>) d.get("relations");
        assertEquals(3L, rel.get("active"));   // RS_04 + RS_06
        assertEquals(3L, rel.get("pending"));  // RS_02
        assertEquals(4L, rel.get("ended"));    // RS_07
        assertEquals(10L, rel.get("total"));

        @SuppressWarnings("unchecked")
        Map<String, Object> adj = (Map<String, Object>) d.get("adjusts");
        assertEquals(2L, adj.get("pending"));
        assertEquals(5L, adj.get("approved"));
        assertEquals(0L, adj.get("rejected"));
        assertEquals(7L, adj.get("total"));

        @SuppressWarnings("unchecked")
        Map<String, Object> win = (Map<String, Object>) d.get("window");
        assertEquals(100L, win.get("plannedSets"));
        assertEquals(75L, win.get("doneSets"));
        assertEquals(new BigDecimal("75.0"), win.get("completionRate"));
    }

    @Test
    void 没有计划组数时完课率为空而不是除零() {
        AdminDashboardServiceImpl svc = service();
        when(mapper.studentStats()).thenReturn(map("total", 0L, "normal", 0L));
        when(adminQuery.overview()).thenReturn(map());
        when(mapper.relationStatusCounts()).thenReturn(List.of());
        when(mapper.adjustStatusCounts()).thenReturn(List.of());
        when(mapper.windowPlannedSets(any(), any())).thenReturn(map("plannedSets", null));
        when(mapper.windowDoneSets(any(), any())).thenReturn(map("doneSets", null));
        when(mapper.dailyTrend(any(), any())).thenReturn(List.of());
        when(mapper.dailyPlanned(any(), any())).thenReturn(List.of());
        when(mapper.coachLoad()).thenReturn(List.of());

        @SuppressWarnings("unchecked")
        Map<String, Object> win = (Map<String, Object>) svc.dashboard().get("window");
        assertNull(win.get("completionRate"));
        assertEquals(0L, win.get("plannedSets"));
    }

    @Test
    void 趋势固定7天且缺的日期补零_DECIMAL也能读() {
        AdminDashboardServiceImpl svc = service();
        LocalDate today = LocalDate.now();
        when(mapper.studentStats()).thenReturn(map("total", 1L, "normal", 1L));
        when(adminQuery.overview()).thenReturn(map());
        when(mapper.relationStatusCounts()).thenReturn(List.of());
        when(mapper.adjustStatusCounts()).thenReturn(List.of());
        when(mapper.windowPlannedSets(any(), any())).thenReturn(map("plannedSets", 0L));
        when(mapper.windowDoneSets(any(), any())).thenReturn(map("doneSets", 0L));
        // SUM() 在 MySQL 里常返回 DECIMAL，这里故意用 BigDecimal 验证能正确转 long
        Map<String, Object> day = new LinkedHashMap<>();
        day.put("statDate", today.toString());
        day.put("plannedSets", new BigDecimal("20"));
        day.put("doneSets", new BigDecimal("15"));
        day.put("activeStudents", 4L);
        when(mapper.dailyTrend(any(), any())).thenReturn(List.of(day));
        when(mapper.dailyPlanned(any(), any())).thenReturn(List.of());
        when(mapper.coachLoad()).thenReturn(List.of(row("coachId", 1L, "displayName", "陈昊")));

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> trend = (List<Map<String, Object>>) svc.dashboard().get("trend");

        assertEquals(7, trend.size());
        assertEquals(today.minusDays(6).toString(), trend.get(0).get("statDate"));
        assertEquals(0L, trend.get(0).get("doneSets"));
        assertEquals(0L, trend.get(0).get("activeStudents"));
        assertEquals(today.toString(), trend.get(6).get("statDate"));
        assertEquals(15L, trend.get(6).get("doneSets"));
        assertEquals(4L, trend.get(6).get("activeStudents"));
    }

    @Test
    void 完课率分母只取今天及以前的应练组() {
        AdminDashboardServiceImpl svc = service();
        LocalDate today = LocalDate.now();
        when(mapper.studentStats()).thenReturn(map("total", 2L, "normal", 2L));
        when(adminQuery.overview()).thenReturn(map());
        when(mapper.relationStatusCounts()).thenReturn(List.of());
        when(mapper.adjustStatusCounts()).thenReturn(List.of());
        // 应练组 200（含未打卡的应练日），实练组 50 → 25.0%
        when(mapper.windowPlannedSets(any(), any())).thenReturn(map("plannedSets", new BigDecimal("200")));
        when(mapper.windowDoneSets(any(), any())).thenReturn(map("doneSets", new BigDecimal("50")));
        when(mapper.dailyTrend(any(), any())).thenReturn(List.of());
        when(mapper.dailyPlanned(any(), any())).thenReturn(List.of());
        when(mapper.coachLoad()).thenReturn(List.of());

        @SuppressWarnings("unchecked")
        Map<String, Object> win = (Map<String, Object>) svc.dashboard().get("window");

        assertEquals(200L, win.get("plannedSets"));
        assertEquals(50L, win.get("doneSets"));
        assertEquals(new BigDecimal("25.0"), win.get("completionRate"));
        // 分母查询窗口右端固定为今天：未来日期的计划组不会被计入
        verify(mapper).windowPlannedSets(today.minusDays(27), today);
        verify(mapper).windowDoneSets(today.minusDays(27), today);
    }

    @Test
    void 趋势计划组数优先取应练组口径且缺打卡也显示应练() {
        AdminDashboardServiceImpl svc = service();
        LocalDate today = LocalDate.now();
        when(mapper.studentStats()).thenReturn(map("total", 1L, "normal", 1L));
        when(adminQuery.overview()).thenReturn(map());
        when(mapper.relationStatusCounts()).thenReturn(List.of());
        when(mapper.adjustStatusCounts()).thenReturn(List.of());
        when(mapper.windowPlannedSets(any(), any())).thenReturn(map("plannedSets", 0L));
        when(mapper.windowDoneSets(any(), any())).thenReturn(map("doneSets", 0L));
        Map<String, Object> todayRow = new LinkedHashMap<>();
        todayRow.put("statDate", today.toString());
        todayRow.put("plannedSets", 99L);   // 摘要里的旧口径值应被应练组覆盖
        todayRow.put("doneSets", 10L);
        todayRow.put("activeStudents", 1L);
        when(mapper.dailyTrend(any(), any())).thenReturn(List.of(todayRow));
        // 昨天只有应练组、没有打卡汇总行
        Map<String, Object> yRow = new LinkedHashMap<>();
        yRow.put("statDate", today.minusDays(1).toString());
        yRow.put("plannedSets", 18L);
        Map<String, Object> tRow = new LinkedHashMap<>();
        tRow.put("statDate", today.toString());
        tRow.put("plannedSets", 30L);
        when(mapper.dailyPlanned(any(), any())).thenReturn(List.of(yRow, tRow));
        when(mapper.coachLoad()).thenReturn(List.of());

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> trend = (List<Map<String, Object>>) svc.dashboard().get("trend");

        assertEquals(7, trend.size());
        assertEquals(18L, trend.get(5).get("plannedSets"));
        assertEquals(0L, trend.get(5).get("doneSets"));
        assertEquals(30L, trend.get(6).get("plannedSets"));
        assertEquals(10L, trend.get(6).get("doneSets"));
    }

    private static Map<String, Object> map(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) m.put(String.valueOf(kv[i]), kv[i + 1]);
        return m;
    }

    private static Map<String, Object> row(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) m.put(String.valueOf(kv[i]), kv[i + 1]);
        return m;
    }
}
