package com.gs.fitgo.relation.application;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisMapperBuilderAssistant;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.gs.fitgo.common.api.dto.ConfirmDTO;
import com.gs.fitgo.common.audit.AuditLogger;
import com.gs.fitgo.common.event.DomainEventPublisher;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.common.notify.NotifyService;
import com.gs.fitgo.common.port.CoachDirectory;
import com.gs.fitgo.common.port.GrantPolicy;
import com.gs.fitgo.relation.domain.GuidanceRelation;
import com.gs.fitgo.relation.repository.GrantMapper;
import com.gs.fitgo.relation.repository.RelationMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** 状态机入口回归：暂停/恢复可操作，申请阶段可拒绝/撤回，且非成员不可操作。 */
class RelationStateEntryTest {
    private RelationMapper relations;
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
        notify = mock(NotifyService.class);
        when(relations.update(any(), any())).thenReturn(1);
        service = new RelationCommandServiceImpl(relations, mock(GrantMapper.class), mock(CoachDirectory.class),
                mock(GrantPolicy.class), mock(DomainEventPublisher.class), mock(AuditLogger.class), notify, 20, 90);
    }

    private GuidanceRelation rel(String status) {
        GuidanceRelation r = new GuidanceRelation();
        r.setRelationId(9001L);
        r.setStudentId(1001L);
        r.setCoachId(2001L);
        r.setRelationStatus(status);
        r.setSourceType("STUDENT_APPLY");
        return r;
    }

    @Test
    void 教练可暂停并恢复服务中关系且双方收到通知() {
        GuidanceRelation r = rel("RS_04");
        when(relations.selectById(9001L)).thenReturn(r);
        service.pause(9001L, 2001L, "COACH");
        assertEquals("RS_05", r.getRelationStatus());
        verify(notify).pushTo(eq(1001L), eq("RELATION_PAUSE"), any());
        service.resume(9001L, 1001L, "STUDENT");
        assertEquals("RS_04", r.getRelationStatus());
        verify(notify).pushTo(eq(2001L), eq("RELATION_RESUME"), any());
    }

    @Test
    void 非成员不能暂停关系() {
        when(relations.selectById(9001L)).thenReturn(rel("RS_04"));
        BizException e = assertThrows(BizException.class, () -> service.pause(9001L, 9999L, "STUDENT"));
        assertEquals(ErrorCode.FORBIDDEN_ROLE, e.getErrorCode());
    }

    @Test
    void 教练拒绝申请进入已解绑并通知学员() {
        GuidanceRelation r = rel("RS_02");
        when(relations.selectById(9001L)).thenReturn(r);
        ConfirmDTO dto = new ConfirmDTO();
        dto.setAgree(false);
        service.confirm(9001L, 2001L, "COACH", dto);
        assertEquals("RS_07", r.getRelationStatus());
        assertEquals("对方拒绝", r.getEndReason());
        assertNotNull(r.getEndedAt());
        verify(notify).pushTo(eq(1001L), eq("RELATION_REJECT"), any());
    }

    @Test
    void 学员可撤回自己的申请() {
        GuidanceRelation r = rel("RS_02");
        when(relations.selectById(9001L)).thenReturn(r);
        ConfirmDTO dto = new ConfirmDTO();
        dto.setAgree(false);
        service.confirm(9001L, 1001L, "STUDENT", dto);
        assertEquals("RS_07", r.getRelationStatus());
        assertEquals("申请方撤回", r.getEndReason());
    }

    @Test
    void 非申请阶段不能拒绝或撤回() {
        when(relations.selectById(9001L)).thenReturn(rel("RS_04"));
        ConfirmDTO dto = new ConfirmDTO();
        dto.setAgree(false);
        BizException e = assertThrows(BizException.class, () -> service.confirm(9001L, 1001L, "STUDENT", dto));
        assertEquals(ErrorCode.STATE_CONFLICT, e.getErrorCode());
    }
}
