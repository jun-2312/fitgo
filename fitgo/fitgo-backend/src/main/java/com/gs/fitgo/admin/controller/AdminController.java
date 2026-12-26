package com.gs.fitgo.admin.controller;

import com.gs.fitgo.admin.application.AdminCommandService;
import com.gs.fitgo.admin.application.AdminDashboardService;
import com.gs.fitgo.admin.application.AdminQueryService;
import com.gs.fitgo.common.api.ApiResponse;
import com.gs.fitgo.common.api.PageResult;
import com.gs.fitgo.common.application.CommonQueryService;
import com.gs.fitgo.common.api.dto.AuditLogDTO;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.common.security.CurrentUserHolder;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * M-08 轻量审核后台：教练资质审核 + 审计日志检索（仅元数据，IDX-07 脱敏）。
 * 管理员不是"只读日志查看器"：资质必须人工审过才能接单，停用与恢复都要留痕。
 * 列表类接口统一 page/size 分页（返回 {list,total,page,size,pages}），避免数据增长后全量截断。
 */
@Tag(name = "M-08 轻量审核后台")
@RestController
@RequestMapping("/api/v1")
public class AdminController {
    private final CommonQueryService query;
    private final AdminQueryService admins;
    private final AdminCommandService command;
    private final AdminDashboardService dashboard;

    public AdminController(CommonQueryService query, AdminQueryService admins, AdminCommandService command,
                           AdminDashboardService dashboard) {
        this.query = query;
        this.admins = admins;
        this.command = command;
        this.dashboard = dashboard;
    }

    @Operation(summary = "API-30 后台检索审计日志（仅元数据，分页）")
    @GetMapping("/admin/audit-logs")
    public ApiResponse<PageResult<AuditLogDTO>> api30(@RequestParam(required = false) String actionType,
                                                      @RequestParam(required = false) Long operatorId,
                                                      @RequestParam(required = false, defaultValue = "1") int page,
                                                      @RequestParam(required = false, defaultValue = "20") int size) {
        return ApiResponse.ok(query.auditLogs(actionType, operatorId, page, size));
    }

    @Operation(summary = "后台概览：教练总数、待审、已通过、可服务")
    @GetMapping("/admin/overview")
    public ApiResponse<Map<String, Object>> overview() {
        return ApiResponse.ok(admins.overview());
    }

    @Operation(summary = "运营看板：规模、近 7 日打卡趋势、28 天完课率、待处理事项与教练负荷（仅汇总元数据）")
    @GetMapping("/admin/dashboard")
    public ApiResponse<Map<String, Object>> dashboard() {
        adminId();
        return ApiResponse.ok(dashboard.dashboard());
    }

    @Operation(summary = "教练列表（按资质状态筛选，分页）")
    @GetMapping("/admin/coaches")
    public ApiResponse<PageResult<Map<String, Object>>> coaches(@RequestParam(required = false) String certStatus,
                                                                @RequestParam(required = false, defaultValue = "1") int page,
                                                                @RequestParam(required = false, defaultValue = "10") int size) {
        adminId();
        return ApiResponse.ok(admins.coachesPage(certStatus, page, size));
    }

    @Operation(summary = "教练资质审核（PASSED / REJECTED / EXPIRED / PENDING）")
    @PostMapping("/admin/coaches/{coachId}/cert-status")
    public ApiResponse<Void> review(@PathVariable Long coachId, @RequestBody Map<String, String> body) {
        String status = body == null ? null : body.get("certStatus");
        command.review(coachId, status, adminId());
        return ApiResponse.ok(null);
    }

    @Operation(summary = "教练服务状态变更（AVAILABLE / UNAVAILABLE / DISABLED）")
    @PostMapping("/admin/coaches/{coachId}/service-status")
    public ApiResponse<Void> serviceStatus(@PathVariable Long coachId, @RequestBody Map<String, String> body) {
        command.updateServiceStatus(coachId, body == null ? null : body.get("serviceStatus"));
        return ApiResponse.ok(null);
    }

    @Operation(summary = "学员管理列表（脱敏，可按姓名/昵称/ID 搜索，分页）")
    @GetMapping("/admin/students")
    public ApiResponse<PageResult<Map<String, Object>>> students(@RequestParam(required = false) String keyword,
                                                                 @RequestParam(required = false, defaultValue = "1") int page,
                                                                 @RequestParam(required = false, defaultValue = "10") int size) {
        adminId();
        return ApiResponse.ok(admins.studentsPage(keyword, page, size));
    }

    @Operation(summary = "学员账号状态管理（NORMAL 恢复 / FROZEN 冻结）")
    @PostMapping("/admin/students/{studentId}/status")
    public ApiResponse<Void> studentStatus(@PathVariable Long studentId, @RequestBody Map<String, String> body) {
        command.updateStudentStatus(studentId, body == null ? null : body.get("accountStatus"), adminId());
        return ApiResponse.ok(null);
    }

    @Operation(summary = "互动与反馈列表（点评/督促/提问/回复，分页）")
    @GetMapping("/admin/feedback")
    public ApiResponse<PageResult<Map<String, Object>>> feedback(@RequestParam(required = false, defaultValue = "1") int page,
                                                                 @RequestParam(required = false, defaultValue = "10") int size) {
        adminId();
        return ApiResponse.ok(admins.feedbackPage(page, size));
    }

    @Operation(summary = "学员评价明细（按周期存档，分页）")
    @GetMapping("/admin/evaluations")
    public ApiResponse<PageResult<Map<String, Object>>> evaluations(@RequestParam(required = false, defaultValue = "1") int page,
                                                                    @RequestParam(required = false, defaultValue = "10") int size) {
        adminId();
        return ApiResponse.ok(admins.evaluationsPage(page, size));
    }

    @Operation(summary = "教练评分聚合（均分 + 评价条数）")
    @GetMapping("/admin/coach-ratings")
    public ApiResponse<List<Map<String, Object>>> coachRatings() {
        adminId();
        return ApiResponse.ok(admins.coachRatings());
    }

    @Operation(summary = "推送系统公告给全体学员与教练")
    @PostMapping("/admin/announcements")
    public ApiResponse<Map<String, Object>> announce(@RequestBody Map<String, String> body) {
        Long adminId = adminId();
        int pushed = command.announce(body == null ? null : body.get("content"), adminId);
        return ApiResponse.ok(Map.of("pushed", pushed));
    }

    private Long adminId() {
        CurrentUserHolder.CurrentUser u = CurrentUserHolder.get();
        if (u == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        if (!"ADMIN".equals(u.getRole())) throw new BizException(ErrorCode.FORBIDDEN_ROLE);
        return u.getUserId();
    }
}
