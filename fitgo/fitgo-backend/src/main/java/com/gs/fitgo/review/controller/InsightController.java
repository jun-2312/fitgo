package com.gs.fitgo.review.controller;

import com.gs.fitgo.common.annotation.GrantType;
import com.gs.fitgo.common.api.ApiResponse;
import com.gs.fitgo.common.api.dto.RelationView;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.common.security.CurrentUserHolder;
import com.gs.fitgo.profile.application.BodyMetricService;
import com.gs.fitgo.relation.application.RelationQueryService;
import com.gs.fitgo.review.application.CoachTodoService;
import com.gs.fitgo.review.application.CoachWorkbenchService;
import com.gs.fitgo.review.application.TrainingLoadService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 学员端 / 教练端增强能力：训练负荷与恢复度、教练工作台周历、训练档案导出。 */
@Tag(name = "M-07 负荷恢复 · 工作台 · 档案导出")
@RestController
@RequestMapping("/api/v1")
public class InsightController {
    private final TrainingLoadService loads;
    private final CoachWorkbenchService workbench;
    private final com.gs.fitgo.review.application.StudentArchiveService archives;
    private final RelationQueryService relations;
    private final BodyMetricService metrics;
    private final CoachTodoService todos;

    public InsightController(TrainingLoadService loads, CoachWorkbenchService workbench,
                             com.gs.fitgo.review.application.StudentArchiveService archives,
                             RelationQueryService relations, BodyMetricService metrics,
                             CoachTodoService todos) {
        this.loads = loads;
        this.workbench = workbench;
        this.archives = archives;
        this.relations = relations;
        this.metrics = metrics;
        this.todos = todos;
    }

    @Operation(summary = "学员查看自己的训练负荷与恢复度（近 N 周，默认 8 周）")
    @GetMapping("/student/load")
    public ApiResponse<Map<String, Object>> myLoad(@RequestParam(required = false, defaultValue = "8") int weeks) {
        CurrentUserHolder.CurrentUser u = user();
        if (!"STUDENT".equals(u.getRole())) throw new BizException(ErrorCode.FORBIDDEN_ROLE, "仅学员可查看自己的负荷");
        RelationView rel = relations.listByStudent(u.getUserId()).stream()
                .filter(r -> "RS_04".equals(r.getRelationStatus()) || "RS_06".equals(r.getRelationStatus())
                        || "RS_05".equals(r.getRelationStatus()))
                .findFirst().orElse(null);
        return ApiResponse.ok(rel == null ? loads.emptyLoad() : loads.load(rel, weeks));
    }

    @Operation(summary = "教练查看某学员的训练负荷与恢复度（含减载建议，用于渐进复制联动）")
    @GetMapping("/coach/relations/{relationId}/load")
    public ApiResponse<Map<String, Object>> relationLoad(@PathVariable Long relationId,
                                                         @RequestParam(required = false, defaultValue = "8") int weeks) {
        CurrentUserHolder.CurrentUser u = user();
        if (!"COACH".equals(u.getRole())) throw new BizException(ErrorCode.FORBIDDEN_ROLE, "仅教练可查看学员负荷");
        RelationView rel = relations.findById(relationId);
        if (rel == null || !u.getUserId().equals(rel.getCoachId())) {
            throw new BizException(ErrorCode.FORBIDDEN_ROLE, "只能查看自己学员的负荷");
        }
        return ApiResponse.ok(loads.load(rel, weeks));
    }

    @Operation(summary = "教练查看某学员的身体数据趋势（需学员开启「个人画像与体测数据」授权；未授权返回 granted=false 与提示）")
    @GetMapping("/coach/relations/{relationId}/metrics")
    public ApiResponse<Map<String, Object>> relationMetrics(@PathVariable Long relationId,
                                                            @RequestParam(required = false, defaultValue = "180") int days) {
        CurrentUserHolder.CurrentUser u = user();
        if (!"COACH".equals(u.getRole())) throw new BizException(ErrorCode.FORBIDDEN_ROLE, "仅教练可查看学员身体数据");
        RelationView rel = relations.findById(relationId);
        if (rel == null || !u.getUserId().equals(rel.getCoachId())) {
            throw new BizException(ErrorCode.FORBIDDEN_ROLE, "只能查看自己学员的身体数据");
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("relationId", relationId);
        out.put("studentId", rel.getStudentId());
        boolean granted = relations.isGranted(relationId, GrantType.PROFILE_BODY);
        out.put("granted", granted);
        if (!granted) {
            out.put("message", "学员未授权身体数据（需学员在「数据授权确认」勾选「个人画像与体测数据」）");
            out.put("metrics", List.of());
            return ApiResponse.ok(out);
        }
        int n = Math.min(Math.max(days, 1), 730);
        LocalDate today = LocalDate.now();
        out.put("metrics", metrics.range(rel.getStudentId(), today.minusDays(n - 1L), today));
        return ApiResponse.ok(out);
    }

    @Operation(summary = "教练工作台周历：名下学员逐日状态 + 负荷风险")
    @GetMapping("/coach/workbench")
    public ApiResponse<Map<String, Object>> workbench(@RequestParam(required = false) String from,
                                                      @RequestParam(required = false) String to) {
        CurrentUserHolder.CurrentUser u = user();
        if (!"COACH".equals(u.getRole())) throw new BizException(ErrorCode.FORBIDDEN_ROLE, "仅教练可使用工作台");
        LocalDate f = parseDate(from, "from");
        LocalDate t = parseDate(to, "to");
        return ApiResponse.ok(workbench.week(u.getUserId(), f, t));
    }

    @Operation(summary = "教练待办中心：首屏汇总待处理反馈 / 连续未打卡 / 授权将到期 / 新身体数据，按紧急度排序")
    @GetMapping("/coach/todo")
    public ApiResponse<Map<String, Object>> todo() {
        CurrentUserHolder.CurrentUser u = user();
        if (!"COACH".equals(u.getRole())) throw new BizException(ErrorCode.FORBIDDEN_ROLE, "仅教练可使用待办中心");
        return ApiResponse.ok(todos.todo(u.getUserId()));
    }

    @Operation(summary = "学员导出训练周报或训练档案（HTML，可直接打印/存档）")
    @GetMapping("/student/export")
    public ResponseEntity<byte[]> export(@RequestParam(required = false, defaultValue = "weekly") String type,
                                         @RequestParam(required = false) String weekOf) {
        CurrentUserHolder.CurrentUser u = user();
        if (!"STUDENT".equals(u.getRole())) throw new BizException(ErrorCode.FORBIDDEN_ROLE, "仅学员可导出自己的训练档案");
        String[] built = archives.build(u.getUserId(), type, weekOf);
        byte[] body = built[1].getBytes(StandardCharsets.UTF_8);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(new MediaType("text", "html", StandardCharsets.UTF_8));
        headers.setContentDisposition(ContentDisposition.attachment().filename(built[0], StandardCharsets.UTF_8).build());
        return ResponseEntity.ok().headers(headers).body(body);
    }

    private static LocalDate parseDate(String raw, String name) {
        if (raw == null || raw.isBlank()) return null;
        try {
            return LocalDate.parse(raw.trim());
        } catch (Exception e) {
            throw new BizException(ErrorCode.PARAM_INVALID, name + " 格式应为 yyyy-MM-dd");
        }
    }

    private CurrentUserHolder.CurrentUser user() {
        CurrentUserHolder.CurrentUser u = CurrentUserHolder.get();
        if (u == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        return u;
    }
}
