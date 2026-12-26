package com.gs.fitgo.auth.application;

import com.gs.fitgo.common.api.dto.AvatarView;
import com.gs.fitgo.common.api.dto.BasicInfoDTO;
import com.gs.fitgo.common.api.dto.CoachApplyDTO;
import com.gs.fitgo.common.api.dto.TokenPairDTO;
import org.springframework.web.multipart.MultipartFile;
import java.util.Map;

/**
 * M-01 写操作唯一入口。密码主认证（需求变更 CHG-01）：
 * API-01 短信验证码（注册/找回辅助） / API-02 手机号+密码登录 / API-03 刷新 /
 * 注册（验证码+密码） / 找回密码（验证码+新密码）。
 */
public interface AuthCommandService {
    Map<String, Object> sendSmsCode(String phone);

    /** 密码主认证：手机号 + BCrypt 密码校验；验证码不再用于登录。 */
    TokenPairDTO login(String phone, String password);

    /** 首次注册：短信验证码验证手机号归属 + 设置密码，自动创建学员账号。 */
    TokenPairDTO register(String phone, String code, String password);

    /** 教练入驻申请：验证码 + 密码 + 资质信息，落 PENDING 待审账号，不签发令牌。 */
    Map<String, Object> applyCoach(CoachApplyDTO dto);

    /** 找回密码：短信验证码校验 + 设置新密码，不签发令牌。 */
    void resetPassword(String phone, String code, String newPassword);

    /** 个人中心修改密码：校验原密码后更新本人哈希。学员改 t_student；教练经端口改 t_coach；管理员为内置账号不支持。 */
    void changePassword(Long userId, String role, String oldPassword, String newPassword);

    TokenPairDTO refresh(String refreshToken);

    /** 退出登录：按 refresh 令牌撤销令牌家族（refresh 白名单 + 本家族 access），幂等且可容忍坏令牌。 */
    void logout(String refreshToken);

    /** 个人信息（姓名 / 性别 / 出生日期）维护：只改 t_student，不产生新的画像版本。 */
    BasicInfoDTO updateBasicInfo(Long studentId, BasicInfoDTO dto);

    /** 上传并设置本人头像（学员改 t_student，教练经端口改 t_coach）；仅图片，旧头像文件随后清理。 */
    AvatarView updateAvatar(Long userId, String role, MultipartFile file);

    /** 移除本人头像；旧头像文件随后清理。 */
    void removeAvatar(Long userId, String role);
}
