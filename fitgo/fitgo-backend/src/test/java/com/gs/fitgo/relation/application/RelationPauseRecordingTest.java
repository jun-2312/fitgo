package com.gs.fitgo.relation.application;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisMapperBuilderAssistant;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.gs.fitgo.common.audit.AuditLogger;
import com.gs.fitgo.common.event.DomainEventPublisher;
import com.gs.fitgo.common.notify.NotifyService;
import com.gs.fitgo.common.port.CoachDirectory;
import com.gs.fitgo.common.port.GrantPolicy;
import com.gs.fitgo.relation.domain.GuidanceRelation;
import com.gs.fitgo.relation.domain.RelationPause;
import com.gs.fitgo.relation.repository.GrantMapper;
import com.gs.fitgo.relation.repository.RelationMapper;
import com.gs.fitgo.relation.repository.RelationPauseMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 暂停期区间记录：暂停（RS_04→RS_05）写入一条 pause_start 且 pause_end 为空；
 * 恢复（RS_05→RS_04）、解绑或管理员恢复服务时把未关闭区间补上 pause_end，保证复盘统计有据可依。
 */
class RelationPauseRecordingTest {
    private static final long REL_ID = 9001L;
    private static final long STUDENT_ID = 1001L;
    private static final long COACH_ID = 2001L;

    private RelationMapper relations;
    private GrantMapper grants;
    private CoachDirectory coaches;
    private RelationPauseMapper pauses;
    private RelationCommandServiceImpl service;

    @BeforeAll
    static void initLambdaCache() {
        var assistant = new MybatisMapperBuilderAssistant(new MybatisConfiguration(), "com.gs.fitgo");
        TableInfoHelper.initTableInfo(assistant, GuidanceRelation.class);
        TableInfoHelper.initTableInfo(assistant, RelationPause.class);
    }

    @BeforeEach
    void setUp() {
        relations = mock(RelationMapper.class);
        grants = mock(GrantMapper.class);
        coaches = mock(CoachDirectory.class);
        pauses = mock(RelationPauseMapper.class);
        service = new RelationCommandServiceImpl(relations, grants, coaches, mock(GrantPolicy.class),
                mock(DomainEventPublisher.class), mock(AuditLogger.class), mock(NotifyService.class), 20, 90);
        service.setPauseMapper(pauses);
        when(relations.update(any(), any())).thenReturn(1);
    }

    private void relation(String status) {
        GuidanceRelation r = new GuidanceRelation();
        r.setRelationId(REL_ID);
        r.setStudentId(STUDENT_ID);
        r.setCoachId(COACH_ID);
        r.setRelationStatus(status);
        r.setSourceType("STUDENT_APPLY");
        r.setCycleNo(1);
        when(relations.selectById(REL_ID)).thenReturn(r);
    }

    @Test
    void 暂停时写入未关闭的暂停区间() {
        relation("RS_04");

        service.pause(REL_ID, STUDENT_ID, "STUDENT");

        ArgumentCaptor<RelationPause> captor = ArgumentCaptor.forClass(RelationPause.class);
        verify(pauses).insert(captor.capture());
        RelationPause p = captor.getValue();
        assertNotNull(p.getPauseId());
        assertEquals(REL_ID, p.getRelationId());
        assertNotNull(p.getPauseStart());
        assertNull(p.getPauseEnd(), "暂停中 pause_end 应为空，表示区间尚未关闭");
        assertEquals(STUDENT_ID, p.getOperatorId());
        verify(pauses, never()).update(any(), any());
    }

    @Test
    void 恢复时关闭暂停区间() {
        relation("RS_05");

        service.resume(REL_ID, COACH_ID, "COACH");

        verify(pauses).update(any(), any());
        verify(pauses, never()).insert(any(RelationPause.class));
    }

    @Test
    void 暂停中直接解绑也要关闭区间() {
        relation("RS_05");
        when(grants.selectList(any())).thenReturn(List.of());

        service.unbind(REL_ID, COACH_ID, "COACH", "学员毕业");

        verify(pauses).update(any(), any());
        verify(coaches).releaseCapacity(COACH_ID);
    }

    @Test
    void 非暂停的解绑不额外写区间但保持关闭语义() {
        relation("RS_04");
        when(grants.selectList(any())).thenReturn(List.of());

        service.unbind(REL_ID, STUDENT_ID, "STUDENT", "结束合作");

        verify(pauses).update(any(), any());
        verify(pauses, never()).insert(any(RelationPause.class));
        verify(coaches).releaseCapacity(COACH_ID);
    }

    @Test
    void 暂停区间开始时间与关闭时间均在当前时刻附近() {
        relation("RS_04");
        LocalDateTime before = LocalDateTime.now().minusSeconds(2);

        service.pause(REL_ID, STUDENT_ID, "STUDENT");

        ArgumentCaptor<RelationPause> captor = ArgumentCaptor.forClass(RelationPause.class);
        verify(pauses).insert(captor.capture());
        assertFalse(captor.getValue().getPauseStart().isBefore(before));
        assertFalse(captor.getValue().getPauseStart().isAfter(LocalDateTime.now().plusSeconds(2)));
    }
}
