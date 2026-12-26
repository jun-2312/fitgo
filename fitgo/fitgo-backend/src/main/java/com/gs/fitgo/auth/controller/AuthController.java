package com.gs.fitgo.auth.controller;

import com.gs.fitgo.auth.application.AuthCommandService;
import com.gs.fitgo.auth.application.AuthQueryService;
import com.gs.fitgo.common.api.ApiResponse;
import com.gs.fitgo.common.api.dto.AvatarView;
import com.gs.fitgo.common.api.dto.BasicInfoDTO;
import com.gs.fitgo.common.api.dto.ChangePasswordDTO;
import com.gs.fitgo.common.api.dto.CoachApplyDTO;
import com.gs.fitgo.common.api.dto.LoginDTO;
import com.gs.fitgo.common.api.dto.PhoneDTO;
import com.gs.fitgo.common.api.dto.RegisterDTO;
import com.gs.fitgo.common.api.dto.ResetPasswordDTO;
import com.gs.fitgo.common.api.dto.TokenPairDTO;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.common.security.CurrentUserHolder;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.util.Map;

/** M-01 认证与会话：API-01～03。刷新令牌仅存 HttpOnly Cookie，访问令牌由响应体返回后存 Pinia 内存。 */
@Tag(name = "M-01 认证与会话")
@RestController
@RequestMapping("/api/v1")
public class AuthController {
    private final AuthCommandService command;
    private final AuthQueryService query;
    private final boolean cookieSecure;

    public AuthController(AuthCommandService command, AuthQueryService query,
                          @Value("${fitgo.jwt.cookie-secure}") boolean cookieSecure) {
        this.command = command;
        this.query = query;
        this.cookieSecure = cookieSecure;
    }

    @Operation(summary = "API-01 发送短信验证码（含 60 s / 每日 10 条频次控制）")
    @PostMapping("/auth/sms-code")
    public ApiResponse<Map<String, Object>> api01(@RequestBody PhoneDTO dto) {
        return ApiResponse.ok(command.sendSmsCode(dto == null ? null : dto.getPhone()));
    }

    @Operation(summary = "API-02 手机号＋密码登录并签发双令牌（CHG-01 密码主认证）")
    @PostMapping("/auth/login")
    public ApiResponse<TokenPairDTO> api02(@RequestBody LoginDTO dto, HttpServletResponse resp) {
        TokenPairDTO pair = command.login(dto == null ? null : dto.getPhone(),
                dto == null ? null : dto.getPassword());
        setRefreshCookie(resp, pair.getRefreshToken());
        return ApiResponse.ok(pair);
    }

    @Operation(summary = "注册：短信验证码 + 自设密码，首次创建学员账号")
    @PostMapping("/auth/register")
    public ApiResponse<TokenPairDTO> register(@RequestBody RegisterDTO dto, HttpServletResponse resp) {
        TokenPairDTO pair = command.register(dto == null ? null : dto.getPhone(),
                dto == null ? null : dto.getCode(), dto == null ? null : dto.getPassword());
        setRefreshCookie(resp, pair.getRefreshToken());
        return ApiResponse.ok(pair);
    }

    @Operation(summary = "教练入驻申请：验证码 + 密码 + 资质信息，落 PENDING 待审，不签发令牌")
    @PostMapping("/auth/coach-apply")
    public ApiResponse<Map<String, Object>> coachApply(@RequestBody CoachApplyDTO dto) {
        return ApiResponse.ok(command.applyCoach(dto));
    }

    @Operation(summary = "找回密码：短信验证码 + 新密码（验证码仅辅助）")
    @PostMapping("/auth/reset-password")
    public ApiResponse<Void> resetPassword(@RequestBody ResetPasswordDTO dto) {
        command.resetPassword(dto == null ? null : dto.getPhone(),
                dto == null ? null : dto.getCode(), dto == null ? null : dto.getNewPassword());
        return ApiResponse.ok(null);
    }

    @Operation(summary = "个人中心修改密码：校验原密码后更新本人密码（学员 / 教练）")
    @PostMapping("/auth/change-password")
    public ApiResponse<Void> changePassword(@RequestBody ChangePasswordDTO dto) {
        CurrentUserHolder.CurrentUser u = CurrentUserHolder.get();
        if (u == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        command.changePassword(u.getUserId(), u.getRole(),
                dto == null ? null : dto.getOldPassword(), dto == null ? null : dto.getNewPassword());
        return ApiResponse.ok(null);
    }

    @Operation(summary = "API-03 刷新访问令牌（单次使用轮换）")
    @PostMapping("/auth/refresh")
    public ApiResponse<TokenPairDTO> api03(HttpServletRequest req, HttpServletResponse resp) {
        String token = readRefreshCookie(req);
        TokenPairDTO pair = command.refresh(token);
        setRefreshCookie(resp, pair.getRefreshToken());
        return ApiResponse.ok(pair);
    }

    @Operation(summary = "退出登录：撤销 refresh 令牌家族并清除 Cookie（幂等）")
    @PostMapping("/auth/logout")
    public ApiResponse<Void> logout(HttpServletRequest req, HttpServletResponse resp) {
        // 撤销令牌家族；坏令牌/无 Cookie 时 command.logout 静默处理，仍清除 Cookie
        command.logout(readRefreshCookie(req));
        clearRefreshCookie(resp);
        return ApiResponse.ok(null);
    }

    @Operation(summary = "读取本人个人信息（姓名 / 性别 / 年龄）")
    @GetMapping("/account/basic")
    public ApiResponse<BasicInfoDTO> basic() {
        return ApiResponse.ok(query.basicInfo(currentUserId()));
    }

    @Operation(summary = "保存本人个人信息（姓名 / 性别 / 出生日期）")
    @PutMapping("/account/basic")
    public ApiResponse<BasicInfoDTO> saveBasic(@RequestBody BasicInfoDTO dto) {
        return ApiResponse.ok(command.updateBasicInfo(currentUserId(), dto));
    }

    @Operation(summary = "上传本人头像（学员 / 教练；仅 JPG / PNG / GIF / WebP 图片，≤10 MB）")
    @PostMapping(value = "/account/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<AvatarView> uploadAvatar(@RequestParam("file") MultipartFile file) {
        CurrentUserHolder.CurrentUser u = CurrentUserHolder.get();
        if (u == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        return ApiResponse.ok(command.updateAvatar(u.getUserId(), u.getRole(), file));
    }

    @Operation(summary = "移除本人头像（学员 / 教练）")
    @DeleteMapping("/account/avatar")
    public ApiResponse<Void> removeAvatar() {
        CurrentUserHolder.CurrentUser u = CurrentUserHolder.get();
        if (u == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        command.removeAvatar(u.getUserId(), u.getRole());
        return ApiResponse.ok(null);
    }

    private Long currentUserId() {
        CurrentUserHolder.CurrentUser u = CurrentUserHolder.get();
        if (u == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        // 个人信息只对学员开放：教练/管理员没有 t_student 行，误调会写出脏数据
        if (!"STUDENT".equals(u.getRole())) throw new BizException(ErrorCode.FORBIDDEN_ROLE);
        return u.getUserId();
    }

    private String readRefreshCookie(HttpServletRequest req) {
        if (req.getCookies() != null) {
            for (Cookie c : req.getCookies()) {
                if ("fitgo_refresh".equals(c.getName())) return c.getValue();
            }
        }
        return null;
    }

    private void setRefreshCookie(HttpServletResponse resp, String token) {
        ResponseCookie cookie = ResponseCookie.from("fitgo_refresh", token)
                .httpOnly(true).secure(cookieSecure).sameSite("Strict")
                .path("/api/v1/auth").maxAge(604800).build();
        resp.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    /** 清除刷新令牌 Cookie：maxAge(0) 让浏览器立即删除，属性与 setRefreshCookie 对齐确保覆盖同一条。 */
    private void clearRefreshCookie(HttpServletResponse resp) {
        ResponseCookie cookie = ResponseCookie.from("fitgo_refresh", "")
                .httpOnly(true).secure(cookieSecure).sameSite("Strict")
                .path("/api/v1/auth").maxAge(0).build();
        resp.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }
}
