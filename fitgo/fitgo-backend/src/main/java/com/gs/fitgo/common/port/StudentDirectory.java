package com.gs.fitgo.common.port;

/**
 * 学员展示目录端口：关系/画像等下游模块只按 ID 读取学员的可展示名称，
 * 不直接接触 M-01 auth.repository，保持模块边界与 ArchUnit 约束。
 */
public interface StudentDirectory {
    /** 学员昵称；不存在时返回 null，调用方自行降级为「学员 + ID 尾号」。 */
    String displayName(Long studentId);

    /** 学员脱敏手机号（138****8000），用于教练端下拉消歧；无实体号时返回 null。 */
    String maskedPhone(Long studentId);

    /** 学员头像的带时效签名读取地址；未设置头像返回空串。 */
    String avatarUrl(Long studentId);
}
