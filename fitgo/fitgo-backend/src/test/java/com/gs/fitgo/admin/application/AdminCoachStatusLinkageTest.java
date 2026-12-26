package com.gs.fitgo.admin.application;

import com.gs.fitgo.admin.domain.CoachAccount;
import com.gs.fitgo.admin.repository.AdminDashboardMapper;
import com.gs.fitgo.admin.repository.AdminMapper;
import com.gs.fitgo.common.audit.AuditLogger;
import com.gs.fitgo.common.notify.NotifyService;
import com.gs.fitgo.common.port.AccountStatusPort;
import com.gs.fitgo.common.port.CoachServiceStatusPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** C3 回归：管理员状态变更必须联动存量指导关系与授权，不能只改 t_coach。 */
class AdminCoachStatusLinkageTest {

    private static final long COACH_ID = 2001L;

    private AdminMapper mapper;
    private CoachServiceStatusPort coachStatus;
    private AdminCommandServiceImpl service;
    private CoachAccount coach;

    @BeforeEach
    void setUp() {
        mapper = mock(AdminMapper.class);
        AuditLogger audit = mock(AuditLogger.class);
        coachStatus = mock(CoachServiceStatusPort.class);
        service = new AdminCommandServiceImpl(mapper, mock(AdminDashboardMapper.class), audit, coachStatus,
                mock(AccountStatusPort.class), mock(NotifyService.class));
        coach = coach("AVAILABLE", "PASSED");
        when(mapper.selectById(COACH_ID)).thenReturn(coach);
    }

    @Test
    void 停用教练会暂停存量关系并冻结授权() {
        service.updateServiceStatus(COACH_ID, "DISABLED");

        assertEquals("DISABLED", coach.getServiceStatus());
        verify(coachStatus).suspendService(eq(COACH_ID), contains("停用"), any());
        verify(coachStatus, never()).resumeService(any(), any());
    }

    @Test
    void 恢复教练会解冻此前暂停的关系() {
        coach.setServiceStatus("DISABLED");

        service.updateServiceStatus(COACH_ID, "AVAILABLE");

        assertEquals("AVAILABLE", coach.getServiceStatus());
        verify(coachStatus).resumeService(eq(COACH_ID), any());
        verify(coachStatus, never()).suspendService(any(), any(), any());
    }

    @Test
    void 仅暂不接单不联动存量关系() {
        service.updateServiceStatus(COACH_ID, "UNAVAILABLE");

        assertEquals("UNAVAILABLE", coach.getServiceStatus());
        verify(coachStatus, never()).suspendService(any(), any(), any());
        verify(coachStatus, never()).resumeService(any(), any());
    }

    @Test
    void 资质失效等同停用并联动关系() {
        service.review(COACH_ID, "REJECTED", 9001L);

        assertEquals("DISABLED", coach.getServiceStatus());
        assertEquals("REJECTED", coach.getCertStatus());
        verify(coachStatus).suspendService(eq(COACH_ID), contains("REJECTED"), eq(9001L));
    }

    @Test
    void 资质通过自动恢复服务并解冻关系() {
        coach.setCertStatus("PENDING");
        coach.setServiceStatus("UNAVAILABLE");

        service.review(COACH_ID, "PASSED", 9001L);

        assertEquals("AVAILABLE", coach.getServiceStatus());
        verify(coachStatus).resumeService(eq(COACH_ID), eq(9001L));
    }

    private CoachAccount coach(String serviceStatus, String certStatus) {
        CoachAccount c = new CoachAccount();
        c.setCoachId(COACH_ID);
        c.setServiceStatus(serviceStatus);
        c.setCertStatus(certStatus);
        return c;
    }
}
