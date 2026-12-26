package com.gs.fitgo.plan.controller;

import com.gs.fitgo.common.api.ApiResponse;
import com.gs.fitgo.common.api.dto.ExerciseDTO;
import com.gs.fitgo.plan.application.ExerciseDictService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 管理端动作库维护：内置与教练自建动作统一查看、新建、编辑、启停。
 * 路径位于 /api/v1/admin/**，由安全配置限定仅 ADMIN 可访问；表 t_exercise 的写权限仍归 M-04。
 */
@Tag(name = "M-08 轻量审核后台 · 动作库维护")
@RestController
@RequestMapping("/api/v1/admin/exercises")
public class ExerciseAdminController {
    private final ExerciseDictService service;

    public ExerciseAdminController(ExerciseDictService service) {
        this.service = service;
    }

    @Operation(summary = "动作库列表（含停用项，可按肌群/关键字/启用状态过滤）")
    @GetMapping
    public ApiResponse<List<ExerciseDTO.View>> list(@RequestParam(required = false) String muscleGroup,
                                                    @RequestParam(required = false) String keyword,
                                                    @RequestParam(required = false) Integer enabled) {
        return ApiResponse.ok(service.adminList(muscleGroup, keyword, enabled));
    }

    @Operation(summary = "新建内置动作（自动校验同名、肌群与默认参数区间）")
    @PostMapping
    public ApiResponse<ExerciseDTO.View> create(@RequestBody ExerciseDTO.Create dto) {
        return ApiResponse.ok(service.adminCreate(dto));
    }

    @Operation(summary = "编辑动作（名称/肌群/默认参数与建议文案）")
    @PutMapping("/{id}")
    public ApiResponse<ExerciseDTO.View> update(@PathVariable Long id, @RequestBody ExerciseDTO.Create dto) {
        return ApiResponse.ok(service.adminUpdate(id, dto));
    }

    @Operation(summary = "启用/停用动作（enabled=true 启用，false 停用；停用不下发教练编辑器）")
    @PostMapping("/{id}/status")
    public ApiResponse<ExerciseDTO.View> status(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        boolean enabled = body != null && Boolean.TRUE.equals(body.get("enabled"));
        return ApiResponse.ok(service.setEnabled(id, enabled));
    }
}
