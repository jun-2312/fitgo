package com.gs.fitgo.profile.controller;

import com.gs.fitgo.common.annotation.GrantSubject;
import com.gs.fitgo.common.annotation.GrantType;
import com.gs.fitgo.common.annotation.RequireGrant;
import com.gs.fitgo.common.api.ApiResponse;
import com.gs.fitgo.common.api.dto.MeasurementDTO;
import com.gs.fitgo.common.api.dto.PlanAdviceDTO;
import com.gs.fitgo.common.api.dto.ProfileDTO;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.common.port.LoadAdviceProvider;
import com.gs.fitgo.common.security.CurrentUserHolder;
import com.gs.fitgo.profile.application.ProfileCommandService;
import com.gs.fitgo.profile.application.ProfileQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;
import java.util.LinkedHashMap;
import java.util.Map;

/** M-02 画像与目标基线：API-04 / 05 / 12（★ 教练查看需 PROFILE_BODY）。 */
@Tag(name = "M-02 画像与目标基线")
@RestController
@RequestMapping("/api/v1")
public class ProfileController {
    private final ProfileCommandService command;
    private final ProfileQueryService query;
    /** 可选注入：让计划建议联动学员历史成绩（依赖倒置端口，实现在下游 M-05）。 */
    private LoadAdviceProvider loadAdvice;

    public ProfileController(ProfileCommandService command, ProfileQueryService query) {
        this.command = command;
        this.query = query;
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    public void setLoadAdvice(LoadAdviceProvider loadAdvice) { this.loadAdvice = loadAdvice; }

    @Operation(summary = "API-04 提交体测记录（FR-02.1 自动生成画像标签）")
    @PutMapping("/profile/measurements")
    public ApiResponse<Map<String, Object>> api04(@RequestBody MeasurementDTO dto) {
        return ApiResponse.ok(command.submitMeasurements(user().getUserId(), dto));
    }

    @Operation(summary = "API-05 查询本人画像与目标基线")
    @GetMapping("/profile/me")
    public ApiResponse<Map<String, Object>> api05() {
        Long uid = user().getUserId();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("profile", query.myProfile(uid));
        out.put("baseline", query.myBaseline(uid));
        return ApiResponse.ok(out);
    }

    @Operation(summary = "API-12 教练查看学员画像（★ 需 PROFILE_BODY）")
    @RequireGrant(GrantType.PROFILE_BODY)
    @GetMapping("/students/{sid}/profile")
    public ApiResponse<ProfileDTO> api12(@GrantSubject @PathVariable("sid") Long sid) {
        return ApiResponse.ok(query.coachView(sid));
    }

    /** 建议不是处方：教练在编制计划时可全部改写，系统只负责把依据讲清楚。 */
    @Operation(summary = "API-12b 教练查看计划参数建议（★ 需 PROFILE_BODY）")
    @RequireGrant(GrantType.PROFILE_BODY)
    @GetMapping("/students/{sid}/plan-advice")
    public ApiResponse<PlanAdviceDTO> advice(@GrantSubject @PathVariable("sid") Long sid) {
        PlanAdviceDTO dto = query.planAdvice(sid);
        if (dto == null) throw new BizException(ErrorCode.PARAM_INVALID, "该学员还没有画像，先让学员填写体测记录");
        if (loadAdvice != null) {
            CurrentUserHolder.CurrentUser u = CurrentUserHolder.get();
            loadAdvice.enrich(dto, sid, u == null ? null : u.getUserId());
        }
        return ApiResponse.ok(dto);
    }

    private CurrentUserHolder.CurrentUser user() {
        CurrentUserHolder.CurrentUser u = CurrentUserHolder.get();
        if (u == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        return u;
    }
}
