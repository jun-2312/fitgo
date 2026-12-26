package com.gs.fitgo.plan.controller;

import com.gs.fitgo.common.api.ApiResponse;
import com.gs.fitgo.common.api.dto.DispatchDTO;
import com.gs.fitgo.common.api.dto.PlanDetailDTO;
import com.gs.fitgo.common.api.dto.PlanDraftDTO;
import com.gs.fitgo.common.api.dto.PlanUpdateDTO;
import com.gs.fitgo.common.api.dto.PlanVersionDTO;
import com.gs.fitgo.common.api.dto.PlanVersionSubmitDTO;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.common.security.CurrentUserHolder;
import com.gs.fitgo.plan.application.PlanCommandService;
import com.gs.fitgo.plan.application.PlanQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;

/** M-04 训练计划：API-13～17。 */
@Tag(name = "M-04 训练计划与日课")
@RestController
@RequestMapping("/api/v1")
public class PlanController {
    private final PlanCommandService command;
    private final PlanQueryService query;

    public PlanController(PlanCommandService command, PlanQueryService query) {
        this.command = command;
        this.query = query;
    }

    @Operation(summary = "API-13 创建计划草稿（教练主导）")
    @PostMapping("/plans")
    public ApiResponse<Map<String, Object>> api13(@RequestBody PlanDraftDTO dto) {
        return ApiResponse.ok(command.createDraft(user().getUserId(), dto));
    }

    @Operation(summary = "API-14 保存计划新版本并展开日课")
    @PostMapping("/plans/{id}/versions")
    public ApiResponse<Map<String, Object>> api14(@PathVariable Long id, @RequestBody PlanVersionSubmitDTO dto) {
        return ApiResponse.ok(command.saveVersion(id, user().getUserId(), dto));
    }

    @Operation(summary = "API-15 派发日课并注册提醒")
    @PostMapping("/plans/{id}/dispatch")
    public ApiResponse<Map<String, Object>> api15(@PathVariable Long id, @RequestBody(required = false) DispatchDTO dto) {
        return ApiResponse.ok(command.dispatch(id, user().getUserId(), dto));
    }

    @Operation(summary = "API-16 查询今日任务")
    @GetMapping("/schedules/today")
    public ApiResponse<Map<String, Object>> api16() {
        return ApiResponse.ok(query.today(user().getUserId()));
    }

    @Operation(summary = "API-17 确认接收计划")
    @PostMapping("/schedules/{id}/ack")
    public ApiResponse<Void> api17(@PathVariable Long id) {
        command.ack(id, user().getUserId());
        return ApiResponse.ok(null);
    }

    /** 附属端点：草稿原地编辑（覆盖周历与动作明细，仅 DRAFT）。 */
    @Operation(summary = "附属：草稿原地编辑")
    @PutMapping("/plans/{id}")
    public ApiResponse<Map<String, Object>> updateDraft(@PathVariable Long id, @RequestBody PlanUpdateDTO dto) {
        return ApiResponse.ok(command.updateDraft(id, user().getUserId(), dto));
    }

    /** 附属端点：删除草稿（已派发版本不可删）。 */
    @Operation(summary = "附属：删除草稿")
    @DeleteMapping("/plans/{id}")
    public ApiResponse<Void> deleteDraft(@PathVariable Long id) {
        command.deleteDraft(id, user().getUserId());
        return ApiResponse.ok(null);
    }

    /** 附属只读端点：教练查看某关系的计划版本列表（不新增 API 编号）。 */
    @Operation(summary = "附属：计划版本列表")
    @GetMapping("/plans/versions")
    public ApiResponse<List<PlanVersionDTO>> versions(@RequestParam Long relationId) {
        return ApiResponse.ok(query.versions(relationId));
    }

    /** 附属只读端点：某个计划版本的完整内容（周期信息 + 按训练日分组的动作明细）。 */
    @Operation(summary = "附属：计划版本详情")
    @GetMapping("/plans/{id}")
    public ApiResponse<PlanDetailDTO> detail(@PathVariable Long id) {
        return ApiResponse.ok(query.detail(id));
    }

    /** 附属端点：把某个版本复制成另一名学员的草稿（模板复用）。 */
    @Operation(summary = "附属：复制计划版本给另一名学员")
    @PostMapping("/plans/{id}/copy")
    public ApiResponse<Map<String, Object>> copy(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Long target = body == null || body.get("relationId") == null ? null
                : Long.valueOf(String.valueOf(body.get("relationId")));
        String summary = body == null || body.get("changeSummary") == null ? null
                : String.valueOf(body.get("changeSummary"));
        return ApiResponse.ok(command.copyToRelation(id, user().getUserId(), target, summary));
    }

    private CurrentUserHolder.CurrentUser user() {
        CurrentUserHolder.CurrentUser u = CurrentUserHolder.get();
        if (u == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        return u;
    }
}
