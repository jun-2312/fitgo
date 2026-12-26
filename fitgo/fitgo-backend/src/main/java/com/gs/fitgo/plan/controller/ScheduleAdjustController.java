package com.gs.fitgo.plan.controller;

import com.gs.fitgo.common.api.ApiResponse;
import com.gs.fitgo.common.api.dto.ScheduleAdjustDTO;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.common.security.CurrentUserHolder;
import com.gs.fitgo.plan.application.ScheduleAdjustService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;
import java.util.List;

/** 附属：训练日调休申请与审批（学员发起、教练审批）。 */
@Tag(name = "M-04 训练计划与日课")
@RestController
@RequestMapping("/api/v1/schedules/adjust")
public class ScheduleAdjustController {
    private final ScheduleAdjustService service;

    public ScheduleAdjustController(ScheduleAdjustService service) { this.service = service; }

    @Operation(summary = "附属：查询计划周期与训练日分布")
    @GetMapping("/calendar")
    public ApiResponse<java.util.Map<String, Object>> calendar() {
        CurrentUserHolder.CurrentUser u = user();
        require(u, "STUDENT");
        return ApiResponse.ok(service.calendar(u.getUserId()));
    }

    @Operation(summary = "附属：学员提交调休申请")
    @PostMapping
    public ApiResponse<ScheduleAdjustDTO.View> apply(@RequestBody ScheduleAdjustDTO.Apply dto) {
        CurrentUserHolder.CurrentUser u = user();
        require(u, "STUDENT");
        return ApiResponse.ok(service.apply(u.getUserId(), dto));
    }

    @Operation(summary = "附属：学员查看自己的调休申请")
    @GetMapping("/mine")
    public ApiResponse<List<ScheduleAdjustDTO.View>> mine() {
        CurrentUserHolder.CurrentUser u = user();
        require(u, "STUDENT");
        return ApiResponse.ok(service.listForStudent(u.getUserId()));
    }

    @Operation(summary = "附属：教练查看学员的调休申请")
    @GetMapping("/coach")
    public ApiResponse<List<ScheduleAdjustDTO.View>> coachList() {
        CurrentUserHolder.CurrentUser u = user();
        require(u, "COACH");
        return ApiResponse.ok(service.listForCoach(u.getUserId()));
    }

    @Operation(summary = "附属：教练审批调休申请")
    @PostMapping("/{id}/review")
    public ApiResponse<ScheduleAdjustDTO.View> review(@PathVariable Long id,
                                                      @RequestBody ScheduleAdjustDTO.Review dto) {
        CurrentUserHolder.CurrentUser u = user();
        require(u, "COACH");
        return ApiResponse.ok(service.review(id, u.getUserId(), dto));
    }

    @Operation(summary = "附属：学员撤回待审批申请")
    @PostMapping("/{id}/cancel")
    public ApiResponse<Void> cancel(@PathVariable Long id) {
        CurrentUserHolder.CurrentUser u = user();
        require(u, "STUDENT");
        service.cancel(id, u.getUserId());
        return ApiResponse.ok(null);
    }

    private CurrentUserHolder.CurrentUser user() {
        CurrentUserHolder.CurrentUser u = CurrentUserHolder.get();
        if (u == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        return u;
    }

    private void require(CurrentUserHolder.CurrentUser u, String role) {
        if (!role.equals(u.getRole())) throw new BizException(ErrorCode.FORBIDDEN_ROLE);
    }
}
