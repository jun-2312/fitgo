package com.gs.fitgo.feedback.controller;

import com.gs.fitgo.common.annotation.GrantSubject;
import com.gs.fitgo.common.annotation.GrantType;
import com.gs.fitgo.common.annotation.RequireGrant;
import com.gs.fitgo.common.api.ApiResponse;
import com.gs.fitgo.common.api.dto.DashboardView;
import com.gs.fitgo.common.api.dto.FeedbackDTO;
import com.gs.fitgo.common.api.dto.QuestionDTO;
import com.gs.fitgo.common.api.dto.RelationView;
import com.gs.fitgo.common.api.dto.ReplyDTO;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.common.security.CurrentUserHolder;
import com.gs.fitgo.feedback.application.FeedbackCommandService;
import com.gs.fitgo.feedback.application.FeedbackQueryService;
import com.gs.fitgo.relation.application.RelationQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;
import java.util.LinkedHashMap;
import java.util.Map;

/** M-06 反馈与互动：API-22～25（★ 看板需 CHECKIN_DETAIL）。 */
@Tag(name = "M-06 反馈与互动")
@RestController
@RequestMapping("/api/v1")
public class FeedbackController {
    private final FeedbackCommandService command;
    private final FeedbackQueryService query;
    private final RelationQueryService relations;

    public FeedbackController(FeedbackCommandService command, FeedbackQueryService query,
                              RelationQueryService relations) {
        this.command = command;
        this.query = query;
        this.relations = relations;
    }

    @Operation(summary = "API-22 教练查看执行率看板（★ 需 CHECKIN_DETAIL）")
    @RequireGrant(GrantType.CHECKIN_DETAIL)
    @GetMapping("/students/{sid}/dashboard")
    public ApiResponse<DashboardView> api22(@GrantSubject @PathVariable("sid") Long sid) {
        return ApiResponse.ok(query.dashboard(sid));
    }

    @Operation(summary = "API-23 提交点评或督促")
    @PostMapping("/feedback")
    public ApiResponse<Map<String, Object>> api23(@RequestBody FeedbackDTO dto) {
        CurrentUserHolder.CurrentUser u = user();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("feedbackId", command.post(u.getUserId(), u.getRole(), dto));
        return ApiResponse.ok(out);
    }

    @Operation(summary = "API-24 学员发起提问")
    @PostMapping("/questions")
    public ApiResponse<Map<String, Object>> api24(@RequestBody QuestionDTO dto) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("feedbackId", command.ask(user().getUserId(), dto));
        return ApiResponse.ok(out);
    }

    @Operation(summary = "API-25 教练回复提问")
    @PostMapping("/questions/{id}/reply")
    public ApiResponse<Map<String, Object>> api25(@PathVariable Long id, @RequestBody ReplyDTO dto) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("feedbackId", command.reply(user().getUserId(), id, dto));
        return ApiResponse.ok(out);
    }

    /** 附属只读端点：某关系的互动列表（不新增 API 编号）。 */
    @Operation(summary = "附属：互动列表")
    @GetMapping("/feedback/list")
    public ApiResponse<?> list(@RequestParam Long relationId) {
        CurrentUserHolder.CurrentUser u = user();
        RelationView r = relations.findById(relationId);
        if (r == null) throw new BizException(ErrorCode.RELATION_INVALID);
        if ("COACH".equals(u.getRole())) {
            if (!u.getUserId().equals(r.getCoachId())) throw new BizException(ErrorCode.FORBIDDEN_ROLE);
        } else if ("STUDENT".equals(u.getRole())) {
            if (!u.getUserId().equals(r.getStudentId())) throw new BizException(ErrorCode.FORBIDDEN_ROLE);
        } else {
            throw new BizException(ErrorCode.FORBIDDEN_ROLE);
        }
        return ApiResponse.ok(query.list(relationId));
    }

    private CurrentUserHolder.CurrentUser user() {
        CurrentUserHolder.CurrentUser u = CurrentUserHolder.get();
        if (u == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        return u;
    }
}
