package com.gs.fitgo.review.controller;

import com.gs.fitgo.common.annotation.GrantSubject;
import com.gs.fitgo.common.annotation.GrantType;
import com.gs.fitgo.common.annotation.RequireGrant;
import com.gs.fitgo.common.api.ApiResponse;
import com.gs.fitgo.common.api.dto.AttendanceView;
import com.gs.fitgo.common.api.dto.CoachEvaluationsView;
import com.gs.fitgo.common.api.dto.EvaluationDTO;
import com.gs.fitgo.common.api.dto.RelationView;
import com.gs.fitgo.common.api.dto.ReportFeedbackDTO;
import com.gs.fitgo.common.api.dto.ReportFeedbackView;
import com.gs.fitgo.common.api.dto.ReportView;
import com.gs.fitgo.common.api.dto.ReviewDTO;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.common.port.GrantPolicy;
import com.gs.fitgo.common.security.CurrentUserHolder;
import com.gs.fitgo.relation.application.RelationQueryService;
import com.gs.fitgo.review.application.ReportFeedbackService;
import com.gs.fitgo.review.application.ReviewCommandService;
import com.gs.fitgo.review.application.ReviewQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

/** M-07 周期复盘与评价：API-26～28（★ 报告需 BODY_REPORT；API-29 归属 M-03）。 */
@Tag(name = "M-07 周期复盘与评价")
@RestController
@RequestMapping("/api/v1")
public class ReviewController {
    private final ReviewCommandService command;
    private final ReviewQueryService query;
    private final ReportFeedbackService feedbacks;
    private final RelationQueryService relations;
    private final GrantPolicy grantPolicy;

    public ReviewController(ReviewCommandService command, ReviewQueryService query,
                            ReportFeedbackService feedbacks, RelationQueryService relations,
                            GrantPolicy grantPolicy) {
        this.command = command;
        this.query = query;
        this.feedbacks = feedbacks;
        this.relations = relations;
        this.grantPolicy = grantPolicy;
    }

    @Operation(summary = "API-26 查询阶段报告（★ 需 BODY_REPORT）")
    @RequireGrant(GrantType.BODY_REPORT)
    @GetMapping("/reports/{cycleId}")
    public ApiResponse<ReportView> api26(@PathVariable Long cycleId,
                                         @GrantSubject @RequestParam("sid") Long sid) {
        // cycleId 即关系 ID。GrantAspect 只校验 sid 的授权，这里必须再校验
        // cycleId 对应的关系确实属于该 sid，否则可带自己的 sid + 别人的 cycleId 越界读取。
        CurrentUserHolder.CurrentUser u = user();
        RelationView rel = relations.findById(cycleId);
        if (rel == null || !sid.equals(rel.getStudentId())) {
            throw new BizException(ErrorCode.RELATION_INVALID);
        }
        if ("STUDENT".equals(u.getRole())) {
            if (!u.getUserId().equals(sid)) throw new BizException(ErrorCode.FORBIDDEN_ROLE);
        } else if ("COACH".equals(u.getRole())) {
            if (!u.getUserId().equals(rel.getCoachId())) throw new BizException(ErrorCode.FORBIDDEN_ROLE);
        } else {
            throw new BizException(ErrorCode.FORBIDDEN_ROLE);
        }
        return ApiResponse.ok(query.report(cycleId, sid));
    }

    @Operation(summary = "附属：教练提交阶段报告批注（服务中关系即可，不需 BODY_REPORT）")
    @PostMapping("/reports/{cycleId}/notes")
    public ApiResponse<ReportFeedbackView> coachNote(@PathVariable Long cycleId,
                                                     @RequestBody ReportFeedbackDTO dto) {
        CurrentUserHolder.CurrentUser u = user();
        if (!"COACH".equals(u.getRole())) throw new BizException(ErrorCode.FORBIDDEN_ROLE);
        return ApiResponse.ok(feedbacks.saveCoachNote(u.getUserId(), cycleId, dto));
    }

    @Operation(summary = "附属：学员提交本期主观反馈（疲劳/酸痛/睡眠/疼痛部位/文字）")
    @PostMapping("/reports/{cycleId}/self-report")
    public ApiResponse<ReportFeedbackView> selfReport(@PathVariable Long cycleId,
                                                      @RequestBody ReportFeedbackDTO dto) {
        CurrentUserHolder.CurrentUser u = user();
        if (!"STUDENT".equals(u.getRole())) throw new BizException(ErrorCode.FORBIDDEN_ROLE);
        return ApiResponse.ok(feedbacks.saveSelfReport(u.getUserId(), cycleId, dto));
    }

    @Operation(summary = "附属：学员出勤（低敏，教练在服务中关系内即可看，不需 CHECKIN_DETAIL）")
    @GetMapping("/students/{sid}/attendance")
    public ApiResponse<AttendanceView> attendance(@PathVariable("sid") Long sid,
                                                  @RequestParam(required = false) Long relationId,
                                                  @RequestParam(required = false, defaultValue = "28") int days) {
        CurrentUserHolder.CurrentUser u = user();
        Long rel = resolveRelation(u, sid, relationId);
        return ApiResponse.ok(query.attendance(rel, sid, days));
    }

    /** 关系归属：教练必须在服务中关系内，学员只能看自己。 */
    private Long resolveRelation(CurrentUserHolder.CurrentUser u, Long sid, Long relationId) {
        if ("STUDENT".equals(u.getRole())) {
            if (!u.getUserId().equals(sid)) throw new BizException(ErrorCode.FORBIDDEN_ROLE);
            if (relationId != null) {
                RelationView r = relations.findById(relationId);
                if (r == null || !sid.equals(r.getStudentId())) throw new BizException(ErrorCode.RELATION_INVALID);
                return relationId;
            }
            return relations.listByStudent(sid).stream()
                    .filter(r -> "RS_04".equals(r.getRelationStatus()) || "RS_06".equals(r.getRelationStatus()))
                    .map(RelationView::getRelationId).findFirst().orElse(null);
        }
        if (!"COACH".equals(u.getRole())) throw new BizException(ErrorCode.FORBIDDEN_ROLE);
        Long rel = grantPolicy.servingRelationId(u.getUserId(), sid);
        if (rel == null) throw new BizException(ErrorCode.RELATION_INVALID,
                "未找到与该学员的服务中指导关系，无法查看出勤");
        return rel;
    }

    @Operation(summary = "API-27 提交周期复盘结论（T-07）")
    @PostMapping("/reviews/{cycleId}")
    public ApiResponse<Void> api27(@PathVariable Long cycleId, @RequestBody ReviewDTO dto) {
        CurrentUserHolder.CurrentUser u = user();
        if (!"COACH".equals(u.getRole())) throw new BizException(ErrorCode.FORBIDDEN_ROLE);
        command.conclude(cycleId, u.getUserId(), dto);
        return ApiResponse.ok(null);
    }

    @Operation(summary = "API-28 评价教练")
    @PostMapping("/evaluations")
    public ApiResponse<Void> api28(@RequestBody EvaluationDTO dto) {
        CurrentUserHolder.CurrentUser u = user();
        if (!"STUDENT".equals(u.getRole())) throw new BizException(ErrorCode.FORBIDDEN_ROLE);
        command.evaluate(u.getUserId(), dto);
        return ApiResponse.ok(null);
    }

    @Operation(summary = "附属：教练查看自己的评分与学员评价（仅本人数据）")
    @GetMapping("/coach/evaluations")
    public ApiResponse<CoachEvaluationsView> coachEvaluations(
            @RequestParam(required = false, defaultValue = "20") int limit) {
        CurrentUserHolder.CurrentUser u = user();
        if (!"COACH".equals(u.getRole())) throw new BizException(ErrorCode.FORBIDDEN_ROLE);
        return ApiResponse.ok(query.coachEvaluations(u.getUserId(), Math.min(Math.max(limit, 1), 50)));
    }

    private CurrentUserHolder.CurrentUser user() {
        CurrentUserHolder.CurrentUser u = CurrentUserHolder.get();
        if (u == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        return u;
    }
}
