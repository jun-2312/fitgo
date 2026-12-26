package com.gs.fitgo.feedback.controller;

import com.gs.fitgo.common.api.ApiResponse;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.common.security.CurrentUserHolder;
import com.gs.fitgo.feedback.application.TrainingFeedbackService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** 训练后反馈闭环：学员提交 → 通知教练 → 教练工作台待处理 → 标记已处理。 */
@Tag(name = "M-06 训练后反馈闭环")
@RestController
@RequestMapping("/api/v1")
public class TrainingFeedbackController {
    private final TrainingFeedbackService service;

    public TrainingFeedbackController(TrainingFeedbackService service) { this.service = service; }

    @Operation(summary = "学员提交训练后反馈（疲劳/酸痛/疼痛部位/补充说明）")
    @PostMapping("/student/training-feedback")
    public ApiResponse<Map<String, Object>> submit(@RequestBody Map<String, Object> body) {
        CurrentUserHolder.CurrentUser u = user();
        if (!"STUDENT".equals(u.getRole())) throw new BizException(ErrorCode.FORBIDDEN_ROLE, "仅学员可提交训练后反馈");
        return ApiResponse.ok(service.submit(u.getUserId(), body));
    }

    @Operation(summary = "学员查看自己的训练后反馈与教练回复")
    @GetMapping("/student/training-feedback")
    public ApiResponse<List<Map<String, Object>>> mine(@RequestParam(required = false, defaultValue = "20") int limit) {
        CurrentUserHolder.CurrentUser u = user();
        if (!"STUDENT".equals(u.getRole())) throw new BizException(ErrorCode.FORBIDDEN_ROLE, "仅学员可查看自己的训练后反馈");
        return ApiResponse.ok(service.listForStudent(u.getUserId(), limit));
    }

    @Operation(summary = "教练查看名下反馈的待处理 / 已处理计数")
    @GetMapping("/coach/training-feedback/summary")
    public ApiResponse<Map<String, Object>> summary() {
        CurrentUserHolder.CurrentUser u = user();
        if (!"COACH".equals(u.getRole())) throw new BizException(ErrorCode.FORBIDDEN_ROLE, "仅教练可查看训练后反馈统计");
        return ApiResponse.ok(service.countsForCoach(u.getUserId()));
    }

    @Operation(summary = "教练查看学员训练后反馈（status=PENDING/HANDLED）")
    @GetMapping("/coach/training-feedback")
    public ApiResponse<List<Map<String, Object>>> list(@RequestParam(required = false) String status,
                                                      @RequestParam(required = false, defaultValue = "50") int limit) {
        CurrentUserHolder.CurrentUser u = user();
        if (!"COACH".equals(u.getRole())) throw new BizException(ErrorCode.FORBIDDEN_ROLE, "仅教练可查看训练后反馈");
        return ApiResponse.ok(service.listForCoach(u.getUserId(), status, limit));
    }

    @Operation(summary = "教练处理训练后反馈（可填写回复）")
    @PostMapping("/coach/training-feedback/{id}/handle")
    public ApiResponse<Map<String, Object>> handle(@PathVariable Long id,
                                                   @RequestBody(required = false) Map<String, Object> body) {
        CurrentUserHolder.CurrentUser u = user();
        if (!"COACH".equals(u.getRole())) throw new BizException(ErrorCode.FORBIDDEN_ROLE, "仅教练可处理训练后反馈");
        String reply = body == null || body.get("reply") == null ? null : String.valueOf(body.get("reply"));
        return ApiResponse.ok(service.handle(u.getUserId(), id, reply));
    }

    private CurrentUserHolder.CurrentUser user() {
        CurrentUserHolder.CurrentUser u = CurrentUserHolder.get();
        if (u == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        return u;
    }
}
