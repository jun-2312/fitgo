package com.gs.fitgo.checkin.controller;

import com.gs.fitgo.common.annotation.GrantSubject;
import com.gs.fitgo.common.annotation.GrantType;
import com.gs.fitgo.common.annotation.RequireGrant;
import com.gs.fitgo.common.api.ApiResponse;
import com.gs.fitgo.common.api.dto.CheckinBackfillDTO;
import com.gs.fitgo.common.api.dto.CheckinSubmitDTO;
import com.gs.fitgo.common.api.dto.ExerciseCurveView;
import com.gs.fitgo.common.api.dto.ExerciseProgressPoint;
import com.gs.fitgo.common.api.dto.LastPerformanceView;
import com.gs.fitgo.common.api.dto.PhotoCredentialDTO;
import com.gs.fitgo.common.api.dto.PhotoTimelineItem;
import com.gs.fitgo.common.api.dto.SetRecordView;
import com.gs.fitgo.common.api.dto.StudentScheduleView;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.common.port.GrantPolicy;
import com.gs.fitgo.common.security.CurrentUserHolder;
import com.gs.fitgo.checkin.application.CheckinCommandService;
import com.gs.fitgo.checkin.application.CheckinQueryService;
import com.gs.fitgo.plan.application.PlanQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** M-05 训练打卡：API-18～21（★ 教练查看明细需 CHECKIN_DETAIL）+ 教练／管理员代录补交。 */
@Tag(name = "M-05 训练会话与打卡")
@RestController
@RequestMapping("/api/v1")
public class CheckinController {
    private final CheckinCommandService command;
    private final CheckinQueryService query;
    private final PlanQueryService plans;
    private final GrantPolicy grantPolicy;

    public CheckinController(CheckinCommandService command, CheckinQueryService query,
                             PlanQueryService plans, GrantPolicy grantPolicy) {
        this.command = command;
        this.query = query;
        this.plans = plans;
        this.grantPolicy = grantPolicy;
    }

    @Operation(summary = "API-18 逐组打卡提交（幂等）")
    @PostMapping("/checkins")
    public ApiResponse<Map<String, Object>> api18(@RequestBody CheckinSubmitDTO dto) {
        return ApiResponse.ok(command.submit(user().getUserId(), dto));
    }

    @Operation(summary = "附属：学员撤回自己误录的一组（重算会话容量与当日汇总）")
    @DeleteMapping("/checkins/{recordId}")
    public ApiResponse<Map<String, Object>> removeSet(@PathVariable Long recordId) {
        CurrentUserHolder.CurrentUser u = user();
        if (!"STUDENT".equals(u.getRole())) throw new BizException(ErrorCode.FORBIDDEN_ROLE, "仅学员本人可撤回自己的打卡");
        return ApiResponse.ok(command.removeSet(u.getUserId(), recordId));
    }

    @Operation(summary = "API-19 签发照片上传凭证（私有读）")
    @PostMapping("/checkins/photos/credential")
    public ApiResponse<PhotoCredentialDTO> api19(@RequestBody(required = false) Map<String, Object> body) {
        String key = body == null ? null : (String) body.get("photoKey");
        return ApiResponse.ok(command.photoCredential(user().getUserId(), key));
    }

    @Operation(summary = "附属：本人打卡照片/视频时间轴（前后对比用，带时效签名地址）")
    @GetMapping("/checkins/photos")
    public ApiResponse<List<PhotoTimelineItem>> myPhotos(@RequestParam(required = false, defaultValue = "24") int limit) {
        CurrentUserHolder.CurrentUser u = user();
        if (!"STUDENT".equals(u.getRole())) throw new BizException(ErrorCode.FORBIDDEN_ROLE, "仅学员可查看自己的训练影像");
        return ApiResponse.ok(query.photoTimeline(u.getUserId(), limit));
    }

    @Operation(summary = "API-20 查询打卡汇总与执行率")
    @GetMapping("/checkins/summary")
    public ApiResponse<Map<String, Object>> api20(@RequestParam(required = false, defaultValue = "7") int days) {
        Long uid = user().getUserId();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("latest", query.latest(uid));
        out.put("recent", query.recent(uid, days));
        return ApiResponse.ok(out);
    }

    @Operation(summary = "附属：按动作的进步曲线（最大重量/容量，★ 需 CHECKIN_DETAIL）")
    @RequireGrant(GrantType.CHECKIN_DETAIL)
    @GetMapping("/students/{sid}/exercise-progress")
    public ApiResponse<List<ExerciseProgressPoint>> exerciseProgress(@GrantSubject @PathVariable("sid") Long sid,
                                                                     @RequestParam(required = false, defaultValue = "56") int days) {
        return ApiResponse.ok(query.exerciseProgress(sid, days));
    }

    @Operation(summary = "附属：学员查看自己的动作成绩进步曲线（估算 1RM，1~10 次有效组）")
    @GetMapping("/student/exercise-progress")
    public ApiResponse<ExerciseCurveView> myExerciseCurve(@RequestParam(required = false, defaultValue = "84") int days) {
        CurrentUserHolder.CurrentUser u = user();
        if (!"STUDENT".equals(u.getRole())) throw new BizException(ErrorCode.FORBIDDEN_ROLE, "仅学员可查看自己的成绩进步曲线");
        return ApiResponse.ok(query.exerciseCurve(u.getUserId(), days));
    }

    @Operation(summary = "附属：教练查看学员动作成绩进步曲线（★ 需 CHECKIN_DETAIL）")
    @RequireGrant(GrantType.CHECKIN_DETAIL)
    @GetMapping("/students/{sid}/exercise-curve")
    public ApiResponse<ExerciseCurveView> coachExerciseCurve(@GrantSubject @PathVariable("sid") Long sid,
                                                             @RequestParam(required = false, defaultValue = "84") int days) {
        CurrentUserHolder.CurrentUser u = user();
        if (!"COACH".equals(u.getRole())) throw new BizException(ErrorCode.FORBIDDEN_ROLE, "仅教练可查看学员的成绩进步曲线");
        return ApiResponse.ok(query.exerciseCurve(sid, days));
    }

    @Operation(summary = "附属：学员打卡页「上次成绩」（各动作最近一次逐组重量 × 次数，用于预填）")
    @GetMapping("/student/last-performance")
    public ApiResponse<List<LastPerformanceView>> myLastPerformance(
            @RequestParam(value = "names", required = false) List<String> names) {
        CurrentUserHolder.CurrentUser u = user();
        if (!"STUDENT".equals(u.getRole())) throw new BizException(ErrorCode.FORBIDDEN_ROLE, "仅学员可查看自己的上次成绩");
        return ApiResponse.ok(query.lastPerformance(u.getUserId(), names));
    }

    @Operation(summary = "API-21 教练查看打卡明细（★ 需 CHECKIN_DETAIL）")
    @RequireGrant(GrantType.CHECKIN_DETAIL)
    @GetMapping("/students/{sid}/checkins")
    public ApiResponse<List<SetRecordView>> api21(@GrantSubject @PathVariable("sid") Long sid,
                                                  @RequestParam(required = false) String date) {
        return ApiResponse.ok(query.detail(sid, date));
    }

    @Operation(summary = "附属：学员日课列表（补交打卡选日期与动作用；教练须服务中关系，管理员直通）")
    @GetMapping("/students/{sid}/schedules")
    public ApiResponse<List<StudentScheduleView>> studentSchedules(
            @PathVariable("sid") Long sid,
            @RequestParam(required = false) Long relationId) {
        CurrentUserHolder.CurrentUser u = user();
        Long rel = resolveRelation(u, sid, relationId, false);
        return ApiResponse.ok(plans.studentSchedules(rel, sid));
    }

    @Operation(summary = "附属：教练／管理员代学员补交上月 1 日至今天任意一天训练打卡（教练须 CHECKIN_DETAIL 授权，写审计）")
    @PostMapping("/students/{sid}/checkins/backfill")
    public ApiResponse<Map<String, Object>> backfill(@PathVariable("sid") Long sid,
                                                     @RequestBody CheckinBackfillDTO dto) {
        CurrentUserHolder.CurrentUser u = user();
        Long rel = resolveRelation(u, sid, null, true);
        // 写入比读取更敏感：教练代录必须同样受「打卡明细」授权约束；管理员为运维角色直通
        if ("COACH".equals(u.getRole()) && !grantPolicy.isGranted(rel, GrantType.CHECKIN_DETAIL)) {
            throw new BizException(ErrorCode.GRANT_REQUIRED,
                    "学员尚未开启「" + GrantType.CHECKIN_DETAIL.getLabel() + "」授权，无法代录打卡");
        }
        return ApiResponse.ok(command.backfill(u.getUserId(), u.getRole(), sid, dto));
    }

    /**
     * 关系归属：教练必须在与 sid 的服务中关系内；管理员直通；学员仅可读自己的日课（不可补交）。
     * 补交属于代录写入，只允许教练与管理员。
     */
    private Long resolveRelation(CurrentUserHolder.CurrentUser u, Long sid, Long relationId, boolean write) {
        String role = u.getRole();
        if ("ADMIN".equals(role)) return relationId;
        if ("COACH".equals(role)) {
            Long rel = grantPolicy.servingRelationId(u.getUserId(), sid);
            if (rel == null) {
                throw new BizException(ErrorCode.RELATION_INVALID,
                        write ? "未找到与该学员的服务中指导关系，无法代录打卡"
                                : "未找到与该学员的服务中指导关系，无法查看日课");
            }
            return rel;
        }
        if ("STUDENT".equals(role) && !write) {
            if (!u.getUserId().equals(sid)) throw new BizException(ErrorCode.FORBIDDEN_ROLE);
            return relationId;
        }
        throw new BizException(ErrorCode.FORBIDDEN_ROLE,
                write ? "仅教练或管理员可以代学员补交打卡" : "无权查看该学员的日课");
    }

    private CurrentUserHolder.CurrentUser user() {
        CurrentUserHolder.CurrentUser u = CurrentUserHolder.get();
        if (u == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        return u;
    }
}
