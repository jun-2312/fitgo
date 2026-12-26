package com.gs.fitgo.relation.application;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisMapperBuilderAssistant;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.gs.fitgo.common.api.dto.ConfirmDTO;
import com.gs.fitgo.common.api.dto.GrantItemDTO;
import com.gs.fitgo.common.api.dto.GrantSubmitDTO;
import com.gs.fitgo.common.audit.AuditLogger;
import com.gs.fitgo.common.event.DomainEventPublisher;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.common.notify.NotifyService;
import com.gs.fitgo.common.port.CoachDirectory;
import com.gs.fitgo.common.port.GrantPolicy;
import com.gs.fitgo.relation.domain.DataGrant;
import com.gs.fitgo.relation.domain.GuidanceRelation;
import com.gs.fitgo.relation.repository.GrantMapper;
import com.gs.fitgo.relation.repository.RelationMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 关系状态流转的并发保护：所有迁移都以「原状态」为条件更新，
 * 影响行数为 0（已被其它请求改动）时必须报状态冲突，且不产生通知/名额/授权副作用。
 */
class RelationConcurrentTransitionTest {
    private static final long REL_ID = 9001L;
    private static final long STUDENT_ID = 1001L;
    private static final long COACH_ID = 2001L;

    private RelationMapper relations;
    private GrantMapper grants;
    private CoachDirectory coaches;
    private DomainEventPublisher events;
    private NotifyService notify;
    private RelationCommandServiceImpl service;

    @BeforeAll
    static void initLambdaCache() {
        var assistant = new MybatisMapperBuilderAssistant(new MybatisConfiguration(), "com.gs.fitgo");
        TableInfoHelper.initTableInfo(assistant, GuidanceRelation.class);
    }

    @BeforeEach
    void setUp() {
        relations = mock(RelationMapper.class);
        grants = mock(GrantMapper.class);
        coaches = mock(CoachDirectory.class);
        events = mock(DomainEventPublisher.class);
        notify = mock(NotifyService.class);
        when(relations.update(any(), any())).thenReturn(1);
        service = new RelationCommandServiceImpl(relations, grants, coaches, mock(GrantPolicy.class),
                events, mock(AuditLogger.class), notify, 20, 90);
    }

    private GuidanceRelation rel(String status) {
        GuidanceRelation r = new GuidanceRelation();
        r.setRelationId(REL_ID);
        r.setStudentId(STUDENT_ID);
        r.setCoachId(COACH_ID);
        r.setRelationStatus(status);
        r.setSourceType("STUDENT_APPLY");
        r.setCycleNo(1);
        r.setApplicantConfirmedAt(LocalDateTime.now().minusHours(1));
        when(relations.selectById(REL_ID)).thenReturn(r);
        return r;
    }

    private void stubUpdateLost() {
        when(relations.update(any(), any())).thenReturn(0);
    }

    @Test
    void 并发暂停失败时报冲突且不发通知() {
        GuidanceRelation r = rel("RS_04");
        stubUpdateLost();

        BizException e = assertThrows(BizException.class, () -> service.pause(REL_ID, STUDENT_ID, "STUDENT"));

        assertEquals(ErrorCode.STATE_CONFLICT, e.getErrorCode());
        assertTrue(e.getMessage().contains("刷新"));
        assertEquals("RS_04", r.getRelationStatus());
        verify(notify, never()).pushTo(anyLong(), anyString(), anyString());
        verify(relations, never()).updateById(any(GuidanceRelation.class));
    }

    @Test
    void 并发恢复失败时报冲突且不发通知() {
        GuidanceRelation r = rel("RS_05");
        stubUpdateLost();

        BizException e = assertThrows(BizException.class, () -> service.resume(REL_ID, COACH_ID, "COACH"));

        assertEquals(ErrorCode.STATE_CONFLICT, e.getErrorCode());
        assertEquals("RS_05", r.getRelationStatus());
        verify(notify, never()).pushTo(anyLong(), anyString(), anyString());
        verify(relations, never()).updateById(any(GuidanceRelation.class));
    }

    @Test
    void 并发续约失败时不递增周期也不发授权提醒() {
        GuidanceRelation r = rel("RS_06");
        stubUpdateLost();

        BizException e = assertThrows(BizException.class, () -> service.renew(REL_ID, COACH_ID, null));

        assertEquals(ErrorCode.STATE_CONFLICT, e.getErrorCode());
        assertEquals(1, r.getCycleNo());
        assertEquals("RS_06", r.getRelationStatus());
        verify(notify, never()).pushTo(anyLong(), anyString(), anyString());
        verify(relations, never()).updateById(any(GuidanceRelation.class));
    }

    @Test
    void 并发解绑失败时不释放名额也不回收授权() {
        rel("RS_04");
        when(grants.selectList(any())).thenReturn(List.of());
        stubUpdateLost();

        BizException e = assertThrows(BizException.class,
                () -> service.unbind(REL_ID, STUDENT_ID, "STUDENT", "正常结束"));

        assertEquals(ErrorCode.STATE_CONFLICT, e.getErrorCode());
        verify(coaches, never()).releaseCapacity(anyLong());
        verify(events, never()).publish(any());
        verify(relations, never()).updateById(any(GuidanceRelation.class));
    }

    @Test
    void 并发拒绝申请失败时不通知对方() {
        GuidanceRelation r = rel("RS_02");
        stubUpdateLost();
        ConfirmDTO dto = new ConfirmDTO();
        dto.setAgree(false);

        BizException e = assertThrows(BizException.class,
                () -> service.confirm(REL_ID, COACH_ID, "COACH", dto));

        assertEquals(ErrorCode.STATE_CONFLICT, e.getErrorCode());
        assertEquals("RS_02", r.getRelationStatus());
        verify(notify, never()).pushTo(anyLong(), anyString(), anyString());
        verify(relations, never()).updateById(any(GuidanceRelation.class));
    }

    @Test
    void 并发确认失败时不进入已确认状态() {
        GuidanceRelation r = rel("RS_02");
        stubUpdateLost();
        ConfirmDTO dto = new ConfirmDTO();
        dto.setAgree(true);

        BizException e = assertThrows(BizException.class,
                () -> service.confirm(REL_ID, COACH_ID, "COACH", dto));

        assertEquals(ErrorCode.STATE_CONFLICT, e.getErrorCode());
        assertEquals("RS_02", r.getRelationStatus());
        verify(relations, never()).updateById(any(GuidanceRelation.class));
    }

    @Test
    void 并发授权达成失败时不重复占名额() {
        rel("RS_03");
        DataGrant g = new DataGrant();
        g.setGrantId(1L);
        g.setRelationId(REL_ID);
        g.setGrantType("PROFILE_BODY");
        g.setIsGranted(0);
        g.setConsentTextVer("v1.0");
        g.setValidUntil(LocalDateTime.now().plusDays(30));
        when(grants.selectOne(any())).thenReturn(g);
        when(coaches.reserveCapacity(COACH_ID, 20)).thenReturn(true);
        stubUpdateLost();
        GrantItemDTO item = new GrantItemDTO();
        item.setGrantType("PROFILE_BODY");
        item.setIsGranted(true);
        item.setConsentTextVer("v1.0");
        GrantSubmitDTO dto = new GrantSubmitDTO();
        dto.setGrants(List.of(item));

        BizException e = assertThrows(BizException.class, () -> service.submitGrants(REL_ID, STUDENT_ID, dto));

        assertEquals(ErrorCode.STATE_CONFLICT, e.getErrorCode());
        verify(relations, never()).updateById(any(GuidanceRelation.class));
    }

    @Test
    void 正常确认以条件更新写入且不再调用无条件更新() {
        GuidanceRelation r = rel("RS_02");
        ConfirmDTO dto = new ConfirmDTO();
        dto.setAgree(true);

        service.confirm(REL_ID, COACH_ID, "COACH", dto);

        assertEquals("RS_03", r.getRelationStatus());
        assertNotNull(r.getInviteeConfirmedAt());
        verify(relations).update(isNull(), any());
        verify(relations, never()).updateById(any(GuidanceRelation.class));
    }

    @Test
    void 正常暂停以条件更新写入并通知对方() {
        GuidanceRelation r = rel("RS_04");

        service.pause(REL_ID, STUDENT_ID, "STUDENT");

        assertEquals("RS_05", r.getRelationStatus());
        verify(relations).update(isNull(), any());
        verify(relations, never()).updateById(any(GuidanceRelation.class));
        verify(notify).pushTo(eq(COACH_ID), eq("RELATION_PAUSE"), anyString());
    }

    @Test
    void 正常续约以条件更新写回服务中并递增周期() {
        GuidanceRelation r = rel("RS_06");

        service.renew(REL_ID, COACH_ID, null);

        assertEquals("RS_04", r.getRelationStatus());
        assertEquals(2, r.getCycleNo());
        assertNull(r.getEndedAt());
        verify(relations).update(isNull(), any());
        verify(relations, never()).updateById(any(GuidanceRelation.class));
        verify(notify).pushTo(eq(STUDENT_ID), eq("GRANT_RENEW"), anyString());
    }
}
