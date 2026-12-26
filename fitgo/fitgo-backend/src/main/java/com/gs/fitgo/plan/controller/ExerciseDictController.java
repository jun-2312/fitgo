package com.gs.fitgo.plan.controller;

import com.gs.fitgo.common.api.ApiResponse;
import com.gs.fitgo.common.api.dto.ExerciseDTO;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.common.security.CurrentUserHolder;
import com.gs.fitgo.plan.application.ExerciseDictService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 附属：动作字典（内置动作 + 教练自建动作），供教练编制计划时选用并带出默认参数。 */
@Tag(name = "M-04 训练计划与日课")
@RestController
@RequestMapping("/api/v1/exercises")
public class ExerciseDictController {
    private final ExerciseDictService service;

    public ExerciseDictController(ExerciseDictService service) { this.service = service; }

    @Operation(summary = "附属：动作字典列表（可按肌群/关键字过滤，教练含本人自建动作）")
    @GetMapping
    public ApiResponse<List<ExerciseDTO.View>> list(@RequestParam(required = false) String muscleGroup,
                                                    @RequestParam(required = false) String keyword) {
        CurrentUserHolder.CurrentUser u = user();
        // 学员也可只读动作库（用于查看动作要点与示范），返回全部启用动作，保证计划里的教练自建动作也能查到；教练只看到内置 + 本人自建
        if (!"STUDENT".equals(u.getRole())) requireStaff(u);
        return ApiResponse.ok(service.list("COACH".equals(u.getRole()) ? u.getUserId() : null, muscleGroup, keyword));
    }

    @Operation(summary = "附属：教练把自建动作存入动作字典")
    @PostMapping
    public ApiResponse<ExerciseDTO.View> create(@RequestBody ExerciseDTO.Create dto) {
        CurrentUserHolder.CurrentUser u = user();
        if (!"COACH".equals(u.getRole())) throw new BizException(ErrorCode.FORBIDDEN_ROLE, "只有教练可以添加动作");
        return ApiResponse.ok(service.create(u.getUserId(), dto));
    }

    @Operation(summary = "附属：停用动作（内置仅管理员、自建仅本人）")
    @PostMapping("/{id}/disable")
    public ApiResponse<Void> disable(@PathVariable Long id) {
        CurrentUserHolder.CurrentUser u = user();
        requireStaff(u);
        service.disable(u.getUserId(), u.getRole(), id);
        return ApiResponse.ok(null);
    }

    private CurrentUserHolder.CurrentUser user() {
        CurrentUserHolder.CurrentUser u = CurrentUserHolder.get();
        if (u == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        return u;
    }

    private void requireStaff(CurrentUserHolder.CurrentUser u) {
        if (!"COACH".equals(u.getRole()) && !"ADMIN".equals(u.getRole())) {
            throw new BizException(ErrorCode.FORBIDDEN_ROLE, "动作字典仅供教练与管理员使用");
        }
    }
}
