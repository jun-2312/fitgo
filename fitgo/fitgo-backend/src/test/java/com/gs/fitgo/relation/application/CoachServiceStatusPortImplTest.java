package com.gs.fitgo.relation.application;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisMapperBuilderAssistant;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.gs.fitgo.common.audit.AuditLogger;
import com.gs.fitgo.common.notify.NotifyService;
import com.gs.fitgo.common.port.GrantPolicy;
import com.gs.fitgo.relation.domain.DataGrant;
import com.gs.fitgo.relation.domain.GuidanceRelation;
import com.gs.fitgo.relation.repository.GrantMapper;
import com.gs.fitgo.relation.repository.RelationMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** C3 端口回归：停用/恢复必须真正改关系状态、冻结/顺延授权并通知双方。 */
class CoachServiceStatusPortImplTest {

    private static final long COACH_ID = 2001L;
    private static final long STUDENT_ID = 1001L;
    private static final long RELATION_ID = 9001L;

    private RelationMapper relations;
    private GrantMapper grants;
    private GrantPolicy policy;
    private AuditLogger audit;
    private NotifyService notify;
    private CoachServiceStatusPortImpl port;

    @BeforeAll
    static void initLambdaCache() {
        var assistant = new MybatisMapperBuilderAssistant(new MybatisConfiguration(), "com.gs.fitgo");
        TableInfoHelper.initTableInfo(assistant, DataGrant.class);
        TableInfoHelper.initTableInfo(assistant, GuidanceRelation.class);
    }

    @BeforeEach
    void setUp() {
        relations = mock(RelationMapper.class);
        grants = mock(GrantMapper.class);
        policy = mock(GrantPolicy.class);
        audit = mock(AuditLogger.class);
        notify = mock(NotifyService.class);
        port = new CoachServiceStatusPortImpl(relations, grants, policy, audit, notify, 90);
    }

    @Test
    void 停用会暂停服务中关系并冻结授权() {
        GuidanceRelation r = relation("RS_04");
        when(relations.selectList(any())).thenReturn(List.of(r));
        when(grants.update(any(), any())).thenReturn(2);

        int affected = port.suspendService(COACH_ID, "管理员停用服务", 9001L);

        assertEquals(1, affected);
        ArgumentCaptor<GuidanceRelation> saved = ArgumentCaptor.forClass(GuidanceRelation.class);
        verify(relations).updateById(saved.capture());
        assertEquals("RS_05", saved.getValue().getRelationStatus());
        verify(grants).update(any(), any());
        verify(policy).evict(RELATION_ID);
        verify(notify).pushTo(eq(STUDENT_ID), eq("COACH_SERVICE_SUSPENDED"), contains("暂停"));
        verify(notify).pushTo(eq(COACH_ID), eq("COACH_SERVICE_SUSPENDED"), contains("暂停"));
        verify(audit).log(eq(9001L), eq("ADMIN"), eq("ADMIN_COACH_SUSPEND"),
                eq("RELATION"), eq(RELATION_ID), eq("RS_04"), eq("RS_05"));
    }

    @Test
    void 恢复会解冻暂停关系并顺延授权() {
        GuidanceRelation r = relation("RS_05");
        when(relations.selectList(any())).thenReturn(List.of(r));
        when(grants.update(any(), any())).thenReturn(2);

        int affected = port.resumeService(COACH_ID, 9001L);

        assertEquals(1, affected);
        ArgumentCaptor<GuidanceRelation> saved = ArgumentCaptor.forClass(GuidanceRelation.class);
        verify(relations).updateById(saved.capture());
        assertEquals("RS_04", saved.getValue().getRelationStatus());
        verify(grants).update(any(), any());
        verify(policy).evict(RELATION_ID);
        verify(notify).pushTo(eq(STUDENT_ID), eq("COACH_SERVICE_RESUMED"), contains("恢复"));
        verify(notify).pushTo(eq(COACH_ID), eq("COACH_SERVICE_RESUMED"), contains("恢复"));
        verify(audit).log(eq(9001L), eq("ADMIN"), eq("ADMIN_COACH_RESUME"),
                eq("RELATION"), eq(RELATION_ID), eq("RS_05"), eq("RS_04"));
    }

    private GuidanceRelation relation(String status) {
        GuidanceRelation r = new GuidanceRelation();
        r.setRelationId(RELATION_ID);
        r.setStudentId(STUDENT_ID);
        r.setCoachId(COACH_ID);
        r.setRelationStatus(status);
        return r;
    }
}
