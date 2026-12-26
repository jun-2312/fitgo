package com.gs.fitgo.review.controller;

import com.gs.fitgo.common.api.ApiResponse;
import com.gs.fitgo.common.api.dto.CoachEvaluationsView;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.common.port.GrantPolicy;
import com.gs.fitgo.common.security.CurrentUserHolder;
import com.gs.fitgo.relation.application.RelationQueryService;
import com.gs.fitgo.review.application.ReportFeedbackService;
import com.gs.fitgo.review.application.ReviewCommandService;
import com.gs.fitgo.review.application.ReviewQueryService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

/** 教练评价接口的角色隔离：只有教练能读取自己的评价，limit 上限 50。 */
class ReviewControllerCoachEvaluationsTest {
    private static final long COACH_ID = 2001L;

    private ReviewQueryService query;
    private ReviewController controller;

    @BeforeEach
    void setUp() {
        query = mock(ReviewQueryService.class);
        controller = new ReviewController(mock(ReviewCommandService.class), query,
                mock(ReportFeedbackService.class), mock(RelationQueryService.class), mock(GrantPolicy.class));
    }

    @AfterEach
    void tearDown() {
        CurrentUserHolder.clear();
    }

    @Test
    void 教练读取自己的评价且limit被限制在50内() {
        CoachEvaluationsView view = new CoachEvaluationsView();
        view.setCount(2);
        when(query.coachEvaluations(COACH_ID, 50)).thenReturn(view);
        CurrentUserHolder.set(new CurrentUserHolder.CurrentUser(COACH_ID, "COACH", "t1"));

        ApiResponse<CoachEvaluationsView> res = controller.coachEvaluations(200);

        assertEquals(20000, res.getCode());
        assertSame(view, res.getData());
        verify(query).coachEvaluations(COACH_ID, 50);
    }

    @Test
    void 非教练角色被拒绝() {
        CurrentUserHolder.set(new CurrentUserHolder.CurrentUser(1001L, "STUDENT", "t2"));

        BizException e = assertThrows(BizException.class, () -> controller.coachEvaluations(20));

        assertEquals(ErrorCode.FORBIDDEN_ROLE, e.getErrorCode());
        verify(query, never()).coachEvaluations(anyLong(), anyInt());
    }
}
