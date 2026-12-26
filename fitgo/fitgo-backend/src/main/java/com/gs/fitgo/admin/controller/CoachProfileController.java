package com.gs.fitgo.admin.controller;

import com.gs.fitgo.admin.application.CoachProfileService;
import com.gs.fitgo.common.api.ApiResponse;
import com.gs.fitgo.common.api.dto.CoachProfileDTO;
import com.gs.fitgo.common.api.dto.CoachProfileView;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.common.security.CurrentUserHolder;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 教练个人中心（附属端点，不新增 API 编号）。
 * 只对 COACH 本人开放：姓名、证书号、资质状态由管理员审核维护，教练可改自己的画像。
 */
@Tag(name = "M-08 教练个人中心")
@RestController
@RequestMapping("/api/v1/coach")
public class CoachProfileController {

    private final CoachProfileService service;

    public CoachProfileController(CoachProfileService service) {
        this.service = service;
    }

    @Operation(summary = "读取教练本人资料（画像 + 资质只读）")
    @GetMapping("/profile")
    public ApiResponse<CoachProfileView> get() {
        return ApiResponse.ok(service.get(coachId()));
    }

    @Operation(summary = "保存教练本人画像（教龄 / 擅长领域 / 擅长人群 / 简介）")
    @PutMapping("/profile")
    public ApiResponse<CoachProfileView> save(@RequestBody CoachProfileDTO dto) {
        return ApiResponse.ok(service.save(coachId(), dto));
    }

    private Long coachId() {
        CurrentUserHolder.CurrentUser u = CurrentUserHolder.get();
        if (u == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        if (!"COACH".equals(u.getRole())) throw new BizException(ErrorCode.FORBIDDEN_ROLE);
        return u.getUserId();
    }
}
