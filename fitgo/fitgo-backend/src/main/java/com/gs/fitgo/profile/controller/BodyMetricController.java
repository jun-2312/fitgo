package com.gs.fitgo.profile.controller;

import com.gs.fitgo.common.api.ApiResponse;
import com.gs.fitgo.common.api.dto.BodyMetricDTO;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.common.security.CurrentUserHolder;
import com.gs.fitgo.profile.application.BodyMetricService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** 学员身体数据记录：体重/体脂/围度趋势与对比。 */
@Tag(name = "M-02 身体数据记录")
@RestController
@RequestMapping("/api/v1/profile/metrics")
public class BodyMetricController {
    private final BodyMetricService service;

    public BodyMetricController(BodyMetricService service) { this.service = service; }

    @Operation(summary = "查询本人身体数据记录（默认近 180 天）")
    @GetMapping
    public ApiResponse<List<BodyMetricDTO>> list(@RequestParam(required = false, defaultValue = "180") int days) {
        return ApiResponse.ok(service.list(student().getUserId(), days));
    }

    @Operation(summary = "记录或覆盖某天的身体数据（同一天只保留一条）")
    @PostMapping
    public ApiResponse<BodyMetricDTO> save(@RequestBody BodyMetricDTO dto) {
        return ApiResponse.ok(service.save(student().getUserId(), dto));
    }

    @Operation(summary = "删除本人的一条身体数据记录")
    @DeleteMapping("/{id}")
    public ApiResponse<Map<String, Object>> remove(@PathVariable Long id) {
        service.remove(student().getUserId(), id);
        return ApiResponse.ok(Map.of("deleted", true));
    }

    private CurrentUserHolder.CurrentUser student() {
        CurrentUserHolder.CurrentUser u = CurrentUserHolder.get();
        if (u == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        if (!"STUDENT".equals(u.getRole())) throw new BizException(ErrorCode.FORBIDDEN_ROLE, "仅学员本人可维护身体数据");
        return u;
    }
}
