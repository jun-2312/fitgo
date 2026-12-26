package com.gs.fitgo.relation.application;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisMapperBuilderAssistant;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.gs.fitgo.common.audit.AuditLogger;
import com.gs.fitgo.common.event.DomainEventPublisher;
import com.gs.fitgo.common.notify.NotifyService;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.common.port.CoachDirectory;
import com.gs.fitgo.common.port.GrantPolicy;
import com.gs.fitgo.relation.domain.GuidanceRelation;
import com.gs.fitgo.relation.repository.GrantMapper;
import com.gs.fitgo.relation.repository.RelationMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;

/** P0-3 回归：解绑必须为关系成员本人，防止任意登录用户凭 relationId 破坏他人关系。 */
class RelationUnbindSecurityTest {

    private RelationMapper relations;
    private GrantMapper grants;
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
        when(relations.update(any(), any())).thenReturn(1);
        CoachDirectory coaches = mock(CoachDirectory.class);
        GrantPolicy policy = mock(GrantPolicy.class);
        DomainEventPublisher events = mock(DomainEventPublisher.class);
        AuditLogger audit = mock(AuditLogger.class);
        service = new RelationCommandServiceImpl(relations, grants, coaches, policy, events, audit, mock(NotifyService.class), 20, 90);
    }

    private GuidanceRelation servingRelation() {
        GuidanceRelation r = new GuidanceRelation();
        r.setRelationId(9001L);
        r.setStudentId(1001L);
        r.setCoachId(2001L);
        r.setRelationStatus("RS_04");   // 服务中，允许迁移到 RS_07
        return r;
    }

    @Test
    void 非关系成员解绑被拒绝且关系不发生任何变更() {
        when(relations.selectById(9001L)).thenReturn(servingRelation());
        when(grants.selectList(any())).thenReturn(Collections.emptyList());

        BizException e = assertThrows(BizException.class,
                () -> service.unbind(9001L, 9999L, "STUDENT", "恶意解绑"));
        assertEquals(ErrorCode.FORBIDDEN_ROLE, e.getErrorCode());

        verify(relations, never()).updateById(any(GuidanceRelation.class));
        verify(relations, never()).update(any(), any());
        verify(relations, never()).delete(any());
    }

    @Test
    void 学员本人可正常解绑() {
        GuidanceRelation r = servingRelation();
        when(relations.selectById(9001L)).thenReturn(r);
        when(grants.selectList(any())).thenReturn(Collections.emptyList());

        assertDoesNotThrow(() -> service.unbind(9001L, 1001L, "STUDENT", "正常结束"));
        assertEquals("RS_07", r.getRelationStatus());
        assertNotNull(r.getEndedAt());
        verify(relations).update(isNull(), any());
        verify(relations, never()).updateById(any(GuidanceRelation.class));
    }

    @Test
    void 教练本人可正常解绑() {
        GuidanceRelation r = servingRelation();
        when(relations.selectById(9001L)).thenReturn(r);
        when(grants.selectList(any())).thenReturn(Collections.emptyList());

        assertDoesNotThrow(() -> service.unbind(9001L, 2001L, "COACH", "正常结束"));
        assertEquals("RS_07", r.getRelationStatus());
        verify(relations).update(isNull(), any());
    }
}
