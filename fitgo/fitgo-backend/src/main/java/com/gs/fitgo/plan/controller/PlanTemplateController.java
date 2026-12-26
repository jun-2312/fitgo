package com.gs.fitgo.plan.controller;

import com.gs.fitgo.common.api.ApiResponse;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.common.security.CurrentUserHolder;
import com.gs.fitgo.plan.application.PlanTemplateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** 教练计划模板库：保存常用周计划、一键套用到新学员（生成草稿后由教练确认派发）。 */
@Tag(name = "M-04 计划模板库")
@RestController
@RequestMapping("/api/v1/coach/plan-templates")
public class PlanTemplateController {
    private final PlanTemplateService service;

    public PlanTemplateController(PlanTemplateService service) {
        this.service = service;
    }

    @Operation(summary = "我的计划模板列表")
    @GetMapping
    public ApiResponse<List<Map<String, Object>>> list() {
        return ApiResponse.ok(service.list(coach()));
    }

    @Operation(summary = "保存计划模板（传 planId 从已有版本保存，或直接传 weeks）")
    @PostMapping
    public ApiResponse<Map<String, Object>> save(@RequestBody Map<String, Object> body) {
        return ApiResponse.ok(service.save(coach(), body));
    }

    @Operation(summary = "删除计划模板")
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        service.delete(coach(), id);
        return ApiResponse.ok(null);
    }

    @Operation(summary = "套用模板到学员：生成新计划草稿并按周展开日课")
    @PostMapping("/{id}/apply")
    public ApiResponse<Map<String, Object>> apply(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return ApiResponse.ok(service.apply(coach(), id, body));
    }

    private Long coach() {
        CurrentUserHolder.CurrentUser u = CurrentUserHolder.get();
        if (u == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        if (!"COACH".equals(u.getRole())) throw new BizException(ErrorCode.FORBIDDEN_ROLE, "仅教练可管理计划模板");
        return u.getUserId();
    }
}
