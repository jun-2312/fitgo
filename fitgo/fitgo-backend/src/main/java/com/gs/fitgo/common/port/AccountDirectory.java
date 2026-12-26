package com.gs.fitgo.common.port;

import com.gs.fitgo.common.api.dto.AccountView;

/** 账号目录端口：教练/管理员账号由 M-08 提供，学员账号由 M-01 自行管理。 */
public interface AccountDirectory {
    /** 按手机号不可逆摘要定位账号；null 表示非教练/管理员账号。 */
    AccountView findByDigest(String phoneDigest);

    /**
     * 密码主认证：按摘要取教练/管理员的 BCrypt 密码哈希，null 表示账号不存在。
     * 管理员为内置账号，哈希来自配置项；教练哈希来自 t_coach.password_hash。
     */
    String passwordHashByDigest(String phoneDigest);

    /** 找回密码：更新教练账号密码哈希；管理员为内置账号不支持在线重置，返回 false。 */
    boolean updatePasswordHash(String phoneDigest, String hash);

    /** 个人中心改密码：按 coachId 读取已通过审核教练的密码哈希，不存在返回 null。 */
    String passwordHashByCoachId(Long coachId);

    /** 个人中心改密码：按 coachId 更新教练密码哈希；仅教练账号，成功返回 true。 */
    boolean updatePasswordByCoachId(Long coachId, String hash);

    /** 头像：读取教练当前头像对象 key；不存在或未设置返回 null。 */
    String coachAvatarKey(Long coachId);

    /** 头像：更新教练头像 key（null 表示移除）；仅存在且已通过审核的教练返回 true。 */
    boolean updateCoachAvatar(Long coachId, String avatarKey);

    /**
     * 教练入驻申请：由 M-01 校验完验证码与唯一性后，委托 M-08 写入一条 PENDING 教练记录。
     * 手机号加密串、密码哈希由调用方（auth）生成后传入；本端口只负责落库，不签发令牌。
     *
     * @return 新建教练 coachId
     */
    Long createCoachApplication(String encryptedPhone, String phoneDigest, String passwordHash,
                                String displayName, String certNo, String specialty,
                                Integer yearsOfExp, String intro);
}
