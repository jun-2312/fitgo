package com.gs.fitgo.relation.controller;

import com.gs.fitgo.common.annotation.GrantType;
import com.gs.fitgo.common.api.ApiResponse;
import com.gs.fitgo.common.api.dto.CoachView;
import com.gs.fitgo.common.api.dto.ConfirmDTO;
import com.gs.fitgo.common.api.dto.GrantSubmitDTO;
import com.gs.fitgo.common.api.dto.RelationApplyDTO;
import com.gs.fitgo.common.api.dto.RelationView;
import com.gs.fitgo.common.api.dto.ReviewDTO;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.common.notify.NotifyService;
import com.gs.fitgo.common.port.CheckinDatePort;
import com.gs.fitgo.common.port.CoachRatingPort;
import com.gs.fitgo.common.port.CoachDirectory;
import com.gs.fitgo.common.port.RelationFlowPort;
import com.gs.fitgo.common.port.StudentDirectory;
import com.gs.fitgo.common.security.CurrentUserHolder;
import com.gs.fitgo.relation.application.RelationCommandService;
import com.gs.fitgo.relation.application.RelationQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** M-03 关系与授权枢纽：API-06～11、API-29；附属只读端点不新增 API 编号。 */
@Tag(name = "M-03 关系与授权（枢纽）")
@RestController
@RequestMapping("/api/v1")
public class RelationController {
    private final RelationCommandService command;
    private final RelationQueryService query;
    private final CoachDirectory coaches;
    private final RelationFlowPort flow;
    private final NotifyService notify;
    private final StudentDirectory students;
    private final CheckinDatePort checkins;
    private final CoachRatingPort ratings;

    public RelationController(RelationCommandService command, RelationQueryService query,
                              CoachDirectory coaches, RelationFlowPort flow, NotifyService notify,
                              StudentDirectory students, CheckinDatePort checkins,
                              CoachRatingPort ratings) {
        this.command = command;
        this.query = query;
        this.coaches = coaches;
        this.flow = flow;
        this.notify = notify;
        this.students = students;
        this.checkins = checkins;
        this.ratings = ratings;
    }

    @Operation(summary = "API-06 浏览与筛选教练（公开信息）")
    @GetMapping("/coaches")
    public ApiResponse<List<CoachView>> api06(@RequestParam(required = false) String specialty,
                                              @RequestParam(required = false, defaultValue = "true") boolean availableOnly) {
        List<CoachView> list = coaches.list(specialty, availableOnly);
        // 学员选教练时能直接看到历史评价均分（来自 t_evaluation，按周期累计）
        Map<Long, CoachRatingPort.Rating> byCoach = ratings == null ? Map.of() : ratings.ratings();
        for (CoachView c : list) {
            CoachRatingPort.Rating rt = byCoach.get(c.getCoachId());
            if (rt != null) {
                c.setRating(rt.avg());
                c.setRatingCount(rt.count());
            }
        }
        return ApiResponse.ok(list);
    }

    @Operation(summary = "API-07 发起绑定申请")
    @PostMapping("/relations/applications")
    public ApiResponse<Map<String, Object>> api07(@RequestBody RelationApplyDTO dto) {
        CurrentUserHolder.CurrentUser u = user();
        Map<String, Object> out = new LinkedHashMap<>();
        Long relationId = command.apply(u.getUserId(), u.getRole(), dto);
        out.put("relationId", relationId);
        // E-06 站内消息：学员发起申请后即时通知被申请的教练，教练端「绑定申请」页可处理
        if (dto != null && dto.getCoachId() != null && "STUDENT".equals(u.getRole())) {
            notify.pushTo(dto.getCoachId(), "RELATION_APPLY",
                    "有学员向你发起绑定申请（关系 " + relationId + "），请在「绑定申请」中处理");
        }
        return ApiResponse.ok(out);
    }

    /** 附属只读端点：教练查看待自己确认的学员申请（RS_02 且由学员发起）。 */
    @Operation(summary = "附属：教练待确认的绑定申请")
    @GetMapping("/relations/applications/pending")
    public ApiResponse<List<RelationView>> pending() {
        CurrentUserHolder.CurrentUser u = user();
        if (!"COACH".equals(u.getRole())) throw new BizException(ErrorCode.FORBIDDEN_ROLE);
        List<RelationView> pending = query.listByCoach(u.getUserId()).stream()
                .filter(r -> "RS_02".equals(r.getRelationStatus())
                        && "STUDENT_APPLY".equals(r.getSourceType()))
                .toList();
        decorate(pending, false);
        return ApiResponse.ok(pending);
    }

    @Operation(summary = "API-08 双向确认")
    @PostMapping("/relations/{id}/confirm")
    public ApiResponse<Void> api08(@PathVariable Long id, @RequestBody ConfirmDTO dto) {
        CurrentUserHolder.CurrentUser u = user();
        command.confirm(id, u.getUserId(), u.getRole(), dto);
        return ApiResponse.ok(null);
    }

    @Operation(summary = "API-09 逐项提交四类授权（默认全关，无一键全选）")
    @PostMapping("/relations/{id}/grants")
    public ApiResponse<Map<String, Object>> api09(@PathVariable Long id, @RequestBody GrantSubmitDTO dto) {
        CurrentUserHolder.CurrentUser u = user();
        if (!"STUDENT".equals(u.getRole())) throw new BizException(ErrorCode.FORBIDDEN_ROLE);
        return ApiResponse.ok(command.submitGrants(id, u.getUserId(), dto));
    }

    @Operation(summary = "API-10 撤销单类授权（≤1 s 生效）")
    @DeleteMapping("/relations/{id}/grants/{type}")
    public ApiResponse<Void> api10(@PathVariable Long id, @PathVariable String type) {
        CurrentUserHolder.CurrentUser u = user();
        if (!"STUDENT".equals(u.getRole())) throw new BizException(ErrorCode.FORBIDDEN_ROLE);
        command.revokeGrant(id, u.getUserId(), type);
        return ApiResponse.ok(null);
    }

    @Operation(summary = "API-11 解绑并回收全部授权")
    @DeleteMapping("/relations/{id}")
    public ApiResponse<Void> api11(@PathVariable Long id, @RequestParam String endReason) {
        CurrentUserHolder.CurrentUser u = user();
        command.unbind(id, u.getUserId(), u.getRole(), endReason);
        return ApiResponse.ok(null);
    }

    /** 附属端点：暂停指导关系（T-05，RS_04 → RS_05）。 */
    @Operation(summary = "附属：暂停指导关系")
    @PostMapping("/relations/{id}/pause")
    public ApiResponse<Void> pause(@PathVariable Long id) {
        CurrentUserHolder.CurrentUser u = user();
        command.pause(id, u.getUserId(), u.getRole());
        return ApiResponse.ok(null);
    }

    /** 附属端点：恢复指导关系（T-06，RS_05 → RS_04）。 */
    @Operation(summary = "附属：恢复指导关系")
    @PostMapping("/relations/{id}/resume")
    public ApiResponse<Void> resume(@PathVariable Long id) {
        CurrentUserHolder.CurrentUser u = user();
        command.resume(id, u.getUserId(), u.getRole());
        return ApiResponse.ok(null);
    }

    @Operation(summary = "API-29 续约（与 M-03 状态机协作，T-08）")
    @PostMapping("/relations/{id}/renew")
    public ApiResponse<Map<String, Object>> api29(@PathVariable Long id,
                                                  @RequestBody(required = false) ReviewDTO dto) {
        CurrentUserHolder.CurrentUser u = user();
        if (!"COACH".equals(u.getRole())) throw new BizException(ErrorCode.FORBIDDEN_ROLE);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("relationId", flow.renew(id, u.getUserId(), dto == null ? null : dto.getNextCycleWeeks()));
        return ApiResponse.ok(out);
    }

    /** 附属只读端点：当前用户的关系与四类授权状态（不新增 API 编号）。 */
    @Operation(summary = "附属：当前关系与授权状态")
    @GetMapping("/relations/current")
    public ApiResponse<Map<String, Object>> current() {
        CurrentUserHolder.CurrentUser u = user();
        List<RelationView> rows = "COACH".equals(u.getRole())
                ? query.listByCoach(u.getUserId()) : query.listByStudent(u.getUserId());
        Map<String, Object> out = new LinkedHashMap<>();
        RelationView active = rows.stream()
                .filter(r -> "RS_04".equals(r.getRelationStatus()) || "RS_06".equals(r.getRelationStatus())
                        || "RS_02".equals(r.getRelationStatus()) || "RS_03".equals(r.getRelationStatus())
                        || "RS_05".equals(r.getRelationStatus()))
                .findFirst().orElse(null);
        decorate(active == null ? List.of() : List.of(active), false);
        out.put("relation", active);
        // 附带当前教练可读姓名，页面无需二次请求即可展示「已绑定谁」
        if (active != null && "STUDENT".equals(u.getRole())) {
            CoachView coach = coaches.find(active.getCoachId());
            out.put("coachName", coach == null ? null : coach.getDisplayName());
            out.put("coachCertNo", coach == null ? null : coach.getCertNo());
            out.put("coachAvatarUrl", coach == null ? "" : coach.getAvatarUrl());
        } else {
            out.put("coachName", null);
            out.put("coachCertNo", null);
            out.put("coachAvatarUrl", "");
        }
        out.put("grants", active == null ? List.of() : query.listGrants(active.getRelationId()));
        out.put("history", rows);
        return ApiResponse.ok(out);
    }

    /** 附属只读端点：教练的服务中学员标识（脱敏，IDX-07）。 */
    @Operation(summary = "附属：教练服务中学员列表")
    @GetMapping("/relations/students")
    public ApiResponse<List<RelationView>> students() {
        CurrentUserHolder.CurrentUser u = user();
        if (!"COACH".equals(u.getRole())) throw new BizException(ErrorCode.FORBIDDEN_ROLE);
        List<RelationView> list = query.listByCoach(u.getUserId()).stream()
                .filter(r -> "RS_04".equals(r.getRelationStatus()) || "RS_06".equals(r.getRelationStatus()))
                .toList();
        decorate(list, true);
        return ApiResponse.ok(list);
    }

    /** 附属只读端点：教练暂停中的学员（RS_05），用于恢复关系。 */
    @Operation(summary = "附属：教练暂停中的学员列表")
    @GetMapping("/relations/students/paused")
    public ApiResponse<List<RelationView>> pausedStudents() {
        CurrentUserHolder.CurrentUser u = user();
        if (!"COACH".equals(u.getRole())) throw new BizException(ErrorCode.FORBIDDEN_ROLE);
        List<RelationView> list = query.listByCoach(u.getUserId()).stream()
                .filter(r -> "RS_05".equals(r.getRelationStatus()))
                .toList();
        decorate(list, true);
        return ApiResponse.ok(list);
    }

    /** 为教练端补齐学员展示名与画像授权状态，避免用 18 位 ID 盲猜。 */
    private void decorate(List<RelationView> rows, boolean withGrant) {
        for (RelationView r : rows) {
            String name = students.displayName(r.getStudentId());
            r.setStudentName(name == null || name.isBlank()
                    ? "学员 " + String.valueOf(r.getStudentId()).substring(
                            Math.max(0, String.valueOf(r.getStudentId()).length() - 4))
                    : name);
            r.setStudentPhoneMasked(students.maskedPhone(r.getStudentId()));
            r.setStudentAvatarUrl(students.avatarUrl(r.getStudentId()));
            if (withGrant) {
                r.setProfileGranted(query.isGranted(r.getRelationId(), GrantType.PROFILE_BODY));
                r.setReportGranted(query.isGranted(r.getRelationId(), GrantType.BODY_REPORT));
                // 低敏出勤：最近一次打卡日期与今天是否练过，不涉及重量次数，故不受 CHECKIN_DETAIL 限制
                String last = checkins.lastCheckinDate(r.getStudentId());
                r.setLastCheckinDate(last);
                r.setTodayCheckedIn(last != null && last.equals(LocalDate.now().toString()));
            }
        }
    }

    private CurrentUserHolder.CurrentUser user() {
        CurrentUserHolder.CurrentUser u = CurrentUserHolder.get();
        if (u == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        return u;
    }
}
