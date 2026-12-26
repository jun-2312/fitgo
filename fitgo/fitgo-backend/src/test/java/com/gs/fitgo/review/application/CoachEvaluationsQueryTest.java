package com.gs.fitgo.review.application;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisMapperBuilderAssistant;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.gs.fitgo.checkin.application.CheckinQueryService;
import com.gs.fitgo.common.api.dto.CoachEvaluationsView;
import com.gs.fitgo.common.port.StudentDirectory;
import com.gs.fitgo.plan.application.PlanQueryService;
import com.gs.fitgo.profile.application.ProfileQueryService;
import com.gs.fitgo.relation.application.RelationQueryService;
import com.gs.fitgo.review.domain.Evaluation;
import com.gs.fitgo.review.repository.EvaluationMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** 教练查看自己的评价：均分/条数按全部评价聚合，明细按时间倒序并遵守 limit，学员名缺失时降级尾号。 */
class CoachEvaluationsQueryTest {
    private static final long COACH_ID = 2001L;

    private EvaluationMapper evaluations;
    private StudentDirectory students;
    private ReviewQueryServiceImpl service;

    @BeforeAll
    static void initLambdaCache() {
        var assistant = new MybatisMapperBuilderAssistant(new MybatisConfiguration(), "com.gs.fitgo");
        TableInfoHelper.initTableInfo(assistant, Evaluation.class);
    }

    @BeforeEach
    void setUp() {
        evaluations = mock(EvaluationMapper.class);
        students = mock(StudentDirectory.class);
        service = new ReviewQueryServiceImpl(mock(CheckinQueryService.class), mock(ProfileQueryService.class),
                mock(RelationQueryService.class), mock(PlanQueryService.class),
                mock(ReportFeedbackService.class), students);
        service.setEvaluationMapper(evaluations);
    }

    private Evaluation ev(long id, long studentId, int score, String content, String updatedAt) {
        Evaluation e = new Evaluation();
        e.setEvaluationId(id);
        e.setRelationId(9000L + id);
        e.setStudentId(studentId);
        e.setCoachId(COACH_ID);
        e.setScore(score);
        e.setContent(content);
        e.setCycleNo(1);
        e.setUpdatedAt(LocalDateTime.parse(updatedAt));
        return e;
    }

    @Test
    void 聚合均分与条数并按limit返回最近评价() {
        when(evaluations.selectList(any())).thenReturn(List.of(
                ev(3L, 7001L, 5, "计划很细致", "2026-12-26T10:30:00"),
                ev(2L, 7002L, 4, "回复很及时", "2026-12-20T09:00:00"),
                ev(1L, 7003L, 4, "还不错", "2026-12-10T09:00:00")));
        when(students.displayName(7001L)).thenReturn("龙纹章");
        when(students.displayName(7002L)).thenReturn(null);

        CoachEvaluationsView v = service.coachEvaluations(COACH_ID, 2);

        assertEquals(3, v.getCount());
        assertEquals(new BigDecimal("4.3"), v.getAvg());   // (5+4+4)/3 = 4.333...
        assertEquals(2, v.getRows().size());
        CoachEvaluationsView.Row first = v.getRows().get(0);
        assertEquals(3L, first.getEvaluationId());
        assertEquals("龙纹章", first.getStudentName());
        assertEquals("2026-12-26 10:30", first.getEvaluatedAt());
        assertEquals("计划很细致", first.getContent());
        assertEquals("学员 7002", v.getRows().get(1).getStudentName());
    }

    @Test
    void 暂无评价时返回空汇总而不是报错() {
        when(evaluations.selectList(any())).thenReturn(List.of());

        CoachEvaluationsView v = service.coachEvaluations(COACH_ID, 20);

        assertEquals(0, v.getCount());
        assertNull(v.getAvg());
        assertTrue(v.getRows().isEmpty());
    }

    @Test
    void 未注入评价Mapper时安全降级为空汇总() {
        ReviewQueryServiceImpl bare = new ReviewQueryServiceImpl(mock(CheckinQueryService.class),
                mock(ProfileQueryService.class), mock(RelationQueryService.class), mock(PlanQueryService.class),
                mock(ReportFeedbackService.class), students);

        CoachEvaluationsView v = bare.coachEvaluations(COACH_ID, 20);

        assertEquals(0, v.getCount());
        assertNull(v.getAvg());
        assertTrue(v.getRows().isEmpty());
    }
}
