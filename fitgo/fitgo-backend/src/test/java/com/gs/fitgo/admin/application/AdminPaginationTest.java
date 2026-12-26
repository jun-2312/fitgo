package com.gs.fitgo.admin.application;

import com.gs.fitgo.admin.domain.CoachAccount;
import com.gs.fitgo.admin.repository.AdminDashboardMapper;
import com.gs.fitgo.admin.repository.AdminMapper;
import com.gs.fitgo.common.api.PageResult;
import com.gs.fitgo.common.application.CommonQueryServiceImpl;
import com.gs.fitgo.common.repository.CommonMapper;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** 管理端列表统一分页：page/size 归一化、总数与页数正确、空页不查明细。 */
class AdminPaginationTest {

    @Test
    void 学员分页透传offset并按total计算页数() {
        AdminMapper coachMapper = mock(AdminMapper.class);
        AdminDashboardMapper dash = mock(AdminDashboardMapper.class);
        AdminQueryServiceImpl svc = new AdminQueryServiceImpl(coachMapper, dash);
        when(dash.countStudents("阿")).thenReturn(25L);
        List<Map<String, Object>> rows = new ArrayList<>();
        rows.add(new LinkedHashMap<>(Map.of("studentId", 1L)));
        when(dash.studentsPage("阿", 10, 20L)).thenReturn(rows);

        PageResult<Map<String, Object>> res = svc.studentsPage(" 阿 ", 3, 10);

        assertEquals(25L, res.getTotal());
        assertEquals(3, res.getPage());
        assertEquals(10, res.getSize());
        assertEquals(3, res.getPages());
        assertEquals(1, res.getList().size());
        verify(dash).studentsPage("阿", 10, 20L);
    }

    @Test
    void 非法的页码与页大小会被钳制且总数0时不查明细() {
        AdminMapper coachMapper = mock(AdminMapper.class);
        AdminDashboardMapper dash = mock(AdminDashboardMapper.class);
        AdminQueryServiceImpl svc = new AdminQueryServiceImpl(coachMapper, dash);
        when(dash.countFeedback()).thenReturn(0L);

        PageResult<Map<String, Object>> res = svc.feedbackPage(-5, 9999);

        assertEquals(1, res.getPage());
        assertEquals(100, res.getSize());
        assertEquals(0L, res.getTotal());
        assertEquals(1, res.getPages());
        assertTrue(res.getList().isEmpty());
        verify(dash, never()).feedbackPage(anyInt(), anyLong());
    }

    @Test
    void 教练分页按筛选条件统计并返回当前页() {
        AdminMapper coachMapper = mock(AdminMapper.class);
        AdminDashboardMapper dash = mock(AdminDashboardMapper.class);
        AdminQueryServiceImpl svc = new AdminQueryServiceImpl(coachMapper, dash);
        when(coachMapper.selectCount(any())).thenReturn(12L);
        CoachAccount c = new CoachAccount();
        c.setCoachId(1001L);
        c.setDisplayName("陈昊");
        c.setCertStatus("PASSED");
        c.setServiceStatus("AVAILABLE");
        when(coachMapper.selectList(any())).thenReturn(List.of(c));

        PageResult<Map<String, Object>> res = svc.coachesPage("PASSED", 2, 5);

        assertEquals(12L, res.getTotal());
        assertEquals(2, res.getPage());
        assertEquals(5, res.getSize());
        assertEquals(3, res.getPages());
        assertEquals(1, res.getList().size());
        assertEquals("陈昊", res.getList().get(0).get("displayName"));
        verify(coachMapper).selectList(any());
    }

    @Test
    void 审计日志按同样口径分页() {
        CommonMapper mapper = mock(CommonMapper.class);
        CommonQueryServiceImpl svc = new CommonQueryServiceImpl(mapper);
        when(mapper.selectCount(any())).thenReturn(41L);
        when(mapper.selectList(any())).thenReturn(List.of());

        PageResult<?> res = svc.auditLogs("GRANT_OPEN", 9L, 2, 20);

        assertEquals(41L, res.getTotal());
        assertEquals(2, res.getPage());
        assertEquals(20, res.getSize());
        assertEquals(3, res.getPages());
        verify(mapper).selectList(any());
    }
}
