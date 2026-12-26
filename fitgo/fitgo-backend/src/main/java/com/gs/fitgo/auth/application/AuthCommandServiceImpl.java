package com.gs.fitgo.auth.application;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.gs.fitgo.auth.domain.StudentAccount;
import com.gs.fitgo.auth.repository.AuthMapper;
import com.gs.fitgo.common.api.dto.AccountView;
import com.gs.fitgo.common.api.dto.AvatarView;
import com.gs.fitgo.common.api.dto.BasicInfoDTO;
import com.gs.fitgo.common.api.dto.CoachApplyDTO;
import com.gs.fitgo.common.api.dto.PhotoUploadDTO;
import com.gs.fitgo.common.api.dto.TokenPairDTO;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.common.outbound.HttpOutboundClient;
import com.gs.fitgo.common.photo.PhotoService;
import com.gs.fitgo.common.port.AccountDirectory;
import com.gs.fitgo.common.security.JwtTokenService;
import com.gs.fitgo.common.util.AesEncryptor;
import com.gs.fitgo.common.util.DesensitizeUtil;
import com.gs.fitgo.common.util.SnowflakeId;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * FR-01 密码主认证（需求变更 CHG-01）：手机号＋BCrypt 密码登录；
 * 短信验证码退为辅助，仅用于首次注册与找回密码。CMP-01 双令牌；刷新令牌单次轮换。
 */
@Service
public class AuthCommandServiceImpl implements AuthCommandService {
    private static final String PHONE_RE = "^1[3-9]\\d{9}$";
    private static final String PASSWORD_RE = "^.{8,64}$";
    private static final int DAILY_LIMIT = 10;
    private static final java.util.Set<String> GENDERS = java.util.Set.of("MALE", "FEMALE", "SECRET");
    private final AuthMapper mapper;
    private final AesEncryptor aes;
    private final PasswordEncoder encoder;
    private final StringRedisTemplate redis;
    private final JwtTokenService tokens;
    private final AccountDirectory accounts;
    private final HttpOutboundClient outbound;
    private final PhotoService photos;
    private final String keyPrefix;
    /**
     * 是否允许把验证码明文返回给前端。安全默认：false。
     * 仅 dev profile 显式开启，用于本地 stub 联调；生产永远关闭，杜绝任意手机号凭明文验证码登录。
     */
    @Value("${fitgo.sms.dev-code-enabled:false}")
    private boolean devCodeEnabled;
    private final SecureRandom random = new SecureRandom();

    public AuthCommandServiceImpl(AuthMapper mapper, AesEncryptor aes, PasswordEncoder encoder,
                                  StringRedisTemplate redis, JwtTokenService tokens,
                                  AccountDirectory accounts, HttpOutboundClient outbound,
                                  PhotoService photos,
                                  @Value("${fitgo.redis.key-prefix}") String keyPrefix) {
        this.mapper = mapper;
        this.aes = aes;
        this.encoder = encoder;
        this.redis = redis;
        this.tokens = tokens;
        this.accounts = accounts;
        this.outbound = outbound;
        this.photos = photos;
        this.keyPrefix = keyPrefix;
    }

    @Override
    public Map<String, Object> sendSmsCode(String phone) {
        if (phone == null || !phone.matches(PHONE_RE)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "手机号格式不正确");
        }
        String digest = DesensitizeUtil.digest(phone);
        String limitKey = keyPrefix + "sms:limit:" + digest;
        if (Boolean.TRUE.equals(redis.hasKey(limitKey))) {
            throw new BizException(ErrorCode.RATE_LIMITED, "60 秒内仅可发送一次验证码");
        }
        String dayKey = keyPrefix + "sms:day:" + digest;
        Long cnt = redis.opsForValue().increment(dayKey);
        if (cnt != null && cnt == 1L) redis.expire(dayKey, Duration.ofDays(1));
        if (cnt != null && cnt > DAILY_LIMIT) throw new BizException(ErrorCode.RATE_LIMITED, "当日验证码次数已达上限");

        String code = String.format("%06d", random.nextInt(1000000));
        redis.opsForValue().set(keyPrefix + "sms:code:" + digest, code, Duration.ofMinutes(5));
        redis.opsForValue().set(limitKey, "1", Duration.ofSeconds(60));

        // 非 stub 通道走真实短信网关；发送失败则清除验证码与限流标记，避免"发失败却算出码"的不一致
        if (!outbound.isStub("E-03") && !outbound.sendSms(phone, code)) {
            redis.delete(keyPrefix + "sms:code:" + digest);
            redis.delete(limitKey);
            throw new BizException(ErrorCode.INTERNAL_ERROR, "短信发送失败，请稍后重试");
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("sent", true);
        out.put("expiresIn", 300);
        out.put("maskedPhone", DesensitizeUtil.phone(phone));
        // 安全边界：devCode 明文回显必须同时满足「显式开关开启」且「stub 通道」。
        // 默认开关关闭，生产 profile 恒为 false，杜绝任意手机号凭明文验证码登录。
        if (devCodeEnabled && outbound.isStub("E-03")) out.put("devCode", code);
        return out;
    }

    @Override
    @Transactional
    public TokenPairDTO login(String phone, String password) {
        if (phone == null || !phone.matches(PHONE_RE) || password == null || password.isBlank()) {
            throw new BizException(ErrorCode.PARAM_INVALID);
        }
        String digest = DesensitizeUtil.digest(phone);

        Long accountId;
        String role;
        StudentAccount stu = mapper.selectOne(Wrappers.<StudentAccount>lambdaQuery()
                .eq(StudentAccount::getPhoneDigest, digest));
        if (stu != null) {
            if (!"NORMAL".equals(stu.getAccountStatus())) {
                throw new BizException(ErrorCode.UNAUTHORIZED, "账号不可用");
            }
            if (!encoder.matches(password, stu.getPasswordHash())) {
                throw new BizException(ErrorCode.UNAUTHORIZED, "手机号或密码错误");
            }
            stu.setLastLoginAt(LocalDateTime.now());
            mapper.updateById(stu);
            accountId = stu.getStudentId();
            role = "STUDENT";
        } else {
            // 教练 / 管理员：通过端口读密码哈希，auth 不直连 admin.repository（架构约束①③）
            AccountView acc = accounts.findByDigest(digest);
            String hash = accounts.passwordHashByDigest(digest);
            if (acc == null || hash == null || !encoder.matches(password, hash)) {
                throw new BizException(ErrorCode.UNAUTHORIZED, "手机号或密码错误");
            }
            if (!"PASSED".equals(acc.getStatus()) && !"AVAILABLE".equals(acc.getStatus())
                    && !"NORMAL".equals(acc.getStatus())) {
                throw new BizException(ErrorCode.UNAUTHORIZED, "账号不可用");
            }
            accountId = acc.getAccountId();
            role = acc.getRole();
        }
        return issue(accountId, role);
    }

    @Override
    @Transactional
    public TokenPairDTO register(String phone, String code, String password) {
        if (phone == null || !phone.matches(PHONE_RE) || !validPassword(password)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "手机号或密码格式不正确（密码 8-64 位）");
        }
        String digest = DesensitizeUtil.digest(phone);
        verifyCode(digest, code);
        // 已存在的账号（学员/教练/管理员）不得通过注册覆盖密码
        if (mapper.selectOne(Wrappers.<StudentAccount>lambdaQuery()
                .eq(StudentAccount::getPhoneDigest, digest)) != null
                || accounts.findByDigest(digest) != null) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "该手机号已注册，请直接登录或找回密码");
        }
        StudentAccount fresh = new StudentAccount();
        fresh.setStudentId(SnowflakeId.next());
        try {
            fresh.setPhone(aes.encrypt(phone));
        } catch (Exception e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "手机号加密失败");
        }
        fresh.setPhoneDigest(digest);
        fresh.setPasswordHash(encoder.encode(password));
        fresh.setNickname("学员" + phone.substring(phone.length() - 4));
        fresh.setAccountStatus("NORMAL");
        LocalDateTime now = LocalDateTime.now();
        fresh.setCreatedAt(now);
        fresh.setUpdatedAt(now);
        fresh.setLastLoginAt(now);
        mapper.insert(fresh);
        return issue(fresh.getStudentId(), "STUDENT");
    }

    @Override
    @Transactional
    public Map<String, Object> applyCoach(CoachApplyDTO dto) {
        if (dto == null || dto.getPhone() == null || !dto.getPhone().matches(PHONE_RE)
                || !validPassword(dto.getPassword())) {
            throw new BizException(ErrorCode.PARAM_INVALID, "手机号或密码格式不正确（密码 8-64 位）");
        }
        String name = dto.getDisplayName() == null ? "" : dto.getDisplayName().trim();
        String certNo = dto.getCertNo() == null ? "" : dto.getCertNo().trim();
        // 现阶段不再要求证书编号：真实姓名仍必填；证书编号若前端未传，落库为空串（表字段 NOT NULL）。
        if (name.isEmpty()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "请填写真实姓名");
        }
        if (name.length() > 50 || certNo.length() > 50) {
            throw new BizException(ErrorCode.PARAM_INVALID, "姓名或证书编号过长");
        }
        Integer years = dto.getYearsOfExp();
        if (years != null && (years < 0 || years > 60)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "从业年限应在 0-60 之间");
        }
        String intro = dto.getIntro() == null ? null : dto.getIntro().trim();
        if (intro != null && intro.length() > 500) {
            throw new BizException(ErrorCode.PARAM_INVALID, "个人简介不能超过 500 字");
        }

        String digest = DesensitizeUtil.digest(dto.getPhone());
        verifyCode(digest, dto.getCode());
        // 与学员注册共用同一唯一性口径：手机号已被学员/教练/管理员占用则拒绝
        if (mapper.selectOne(Wrappers.<StudentAccount>lambdaQuery()
                .eq(StudentAccount::getPhoneDigest, digest)) != null
                || accounts.findByDigest(digest) != null) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "该手机号已注册，请直接登录");
        }
        String encryptedPhone;
        try {
            encryptedPhone = aes.encrypt(dto.getPhone());
        } catch (Exception e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "手机号加密失败");
        }
        Long coachId = accounts.createCoachApplication(encryptedPhone, digest, encoder.encode(dto.getPassword()),
                name, certNo, dto.getSpecialty(), years, intro);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("coachId", String.valueOf(coachId));
        out.put("certStatus", "PENDING");
        out.put("message", "入驻申请已提交，请等待管理员审核资质后再登录");
        return out;
    }

    @Override
    @Transactional
    public void resetPassword(String phone, String code, String newPassword) {
        if (phone == null || !phone.matches(PHONE_RE) || !validPassword(newPassword)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "手机号或密码格式不正确（密码 8-64 位）");
        }
        String digest = DesensitizeUtil.digest(phone);
        verifyCode(digest, code);
        String hash = encoder.encode(newPassword);

        StudentAccount stu = mapper.selectOne(Wrappers.<StudentAccount>lambdaQuery()
                .eq(StudentAccount::getPhoneDigest, digest));
        if (stu != null) {
            stu.setPasswordHash(hash);
            mapper.updateById(stu);
            return;
        }
        AccountView acc = accounts.findByDigest(digest);
        if (acc == null || !accounts.updatePasswordHash(digest, hash)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "该手机号未注册，或该账号不支持在线重置密码");
        }
    }

    @Override
    @Transactional
    public void changePassword(Long userId, String role, String oldPassword, String newPassword) {
        if (userId == null || role == null || oldPassword == null || oldPassword.isBlank()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "请填写原密码与新密码");
        }
        if (!validPassword(newPassword)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "新密码需为 8-64 位");
        }
        if (oldPassword.equals(newPassword)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "新密码不能与原密码相同");
        }
        if ("STUDENT".equals(role)) {
            StudentAccount stu = mapper.selectById(userId);
            if (stu == null) throw new BizException(ErrorCode.PARAM_INVALID, "学员账号不存在");
            if (!encoder.matches(oldPassword, stu.getPasswordHash())) {
                throw new BizException(ErrorCode.PARAM_INVALID, "原密码不正确");
            }
            stu.setPasswordHash(encoder.encode(newPassword));
            stu.setUpdatedAt(LocalDateTime.now());
            mapper.updateById(stu);
            return;
        }
        if ("COACH".equals(role)) {
            String oldHash = accounts.passwordHashByCoachId(userId);
            if (oldHash == null) throw new BizException(ErrorCode.PARAM_INVALID, "教练账号不存在或尚未通过审核");
            if (!encoder.matches(oldPassword, oldHash)) {
                throw new BizException(ErrorCode.PARAM_INVALID, "原密码不正确");
            }
            if (!accounts.updatePasswordByCoachId(userId, encoder.encode(newPassword))) {
                throw new BizException(ErrorCode.INTERNAL_ERROR, "密码更新失败，请稍后重试");
            }
            return;
        }
        // 管理员为内置账号（密码来自 fitgo.admin.password-hash 配置），不落表、不支持在线修改
        throw new BizException(ErrorCode.PARAM_INVALID, "管理员账号为内置账号，密码由部署配置管理，不支持在此修改");
    }

    /** 验证码只校验一次，验证通过即销毁，防止重放。 */
    private void verifyCode(String digest, String code) {
        String codeKey = keyPrefix + "sms:code:" + digest;
        String stored = redis.opsForValue().get(codeKey);
        if (stored == null || !stored.equals(code)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "验证码错误或已过期");
        }
        redis.delete(codeKey);
    }

    private boolean validPassword(String password) {
        return password != null && password.matches(PASSWORD_RE);
    }

    @Override
    public TokenPairDTO refresh(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        Claims c;
        try {
            c = tokens.parse(refreshToken);
        } catch (JwtException | IllegalArgumentException e) {
            throw new BizException(ErrorCode.TOKEN_EXPIRED);
        }
        if (!"refresh".equals(c.get("typ", String.class))) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        String oldJti = c.get("tokenId", String.class);
        if (!tokens.consumeRefresh(oldJti)) {
            throw new BizException(ErrorCode.TOKEN_REVOKED, "刷新令牌已使用或已吊销");
        }
        Object raw = c.get("userId");
        Long uid = raw instanceof Number ? ((Number) raw).longValue() : null;
        String role = c.get("role", String.class);
        if (uid == null || role == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        // 令牌家族轮换：吊销本家族旧 refresh 与旧 access，前端必须凭新访问令牌重放一次（request.ts 单飞刷新）
        // 旧 refresh 按 refreshTtl 吊销（覆盖其 7 天全寿命），杜绝吊销过期后旧令牌仍可用。
        tokens.revoke(oldJti, tokens.getRefreshTtl());
        String oldAccessJti = c.get("accessId", String.class);
        if (oldAccessJti != null) tokens.revoke(oldAccessJti);
        return issue(uid, role);
    }

    /** 姓名 / 性别 / 生日：只写 t_student，不动画像版本，避免「改个名字生成一次新画像」。 */
    @Override
    @Transactional
    public BasicInfoDTO updateBasicInfo(Long studentId, BasicInfoDTO dto) {
        if (studentId == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        if (dto == null) throw new BizException(ErrorCode.PARAM_INVALID);
        StudentAccount row = mapper.selectById(studentId);
        if (row == null) throw new BizException(ErrorCode.PARAM_INVALID, "学员不存在");

        String name = dto.getRealName() == null ? null : dto.getRealName().trim();
        if (name != null && name.isEmpty()) name = null;
        if (name != null && name.length() > 30) {
            throw new BizException(ErrorCode.PARAM_INVALID, "姓名最多 30 个字");
        }
        String gender = dto.getGender() == null ? null : dto.getGender().trim().toUpperCase();
        if (gender != null && gender.isEmpty()) gender = null;
        if (gender != null && !GENDERS.contains(gender)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "性别只能是 男 / 女 / 不透露");
        }
        LocalDate birth = null;
        if (dto.getBirthDate() != null && !dto.getBirthDate().isBlank()) {
            try {
                birth = LocalDate.parse(dto.getBirthDate().trim());
            } catch (RuntimeException e) {
                throw new BizException(ErrorCode.PARAM_INVALID, "出生日期格式应为 2000-01-01");
            }
            LocalDate today = LocalDate.now();
            if (birth.isBefore(LocalDate.of(1900, 1, 1)) || birth.isAfter(today)) {
                throw new BizException(ErrorCode.PARAM_INVALID, "出生日期不在合理区间");
            }
            Integer age = AuthQueryServiceImpl.ageOf(birth);
            if (age != null && age < 10) {
                throw new BizException(ErrorCode.PARAM_INVALID, "年龄过小，本服务面向 14 岁以上人群");
            }
        }
        row.setRealName(name);
        row.setGender(gender);
        row.setBirthDate(birth);
        row.setUpdatedAt(LocalDateTime.now());
        mapper.updateById(row);

        BasicInfoDTO out = new BasicInfoDTO();
        out.setStudentId(String.valueOf(row.getStudentId()));
        out.setNickname(row.getNickname());
        out.setRealName(row.getRealName());
        out.setGender(row.getGender());
        out.setBirthDate(row.getBirthDate() == null ? null : row.getBirthDate().toString());
        out.setAge(AuthQueryServiceImpl.ageOf(row.getBirthDate()));
        out.setAvatarKey(row.getAvatarKey());
        out.setAvatarUrl(row.getAvatarKey() == null || row.getAvatarKey().isBlank()
                ? "" : photos.issueDownloadUrl(row.getAvatarKey()));
        return out;
    }

    /**
     * 退出登录：从 refresh 令牌中取出 tokenId 与绑定的 accessId，撤销整个令牌家族。
     * refresh 白名单删除 + 按 refreshTtl 全寿命吊销（令牌家族轮换后旧令牌也不得复活）；
     * 本家族 access 一并吊销。坏令牌/空令牌静默处理，Cookie 仍由控制器清除，保证前端一定能退出。
     */
    @Override
    public void logout(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) return;
        try {
            Claims c = tokens.parse(refreshToken);
            if (!"refresh".equals(c.get("typ", String.class))) return;
            String refreshJti = c.get("tokenId", String.class);
            tokens.consumeRefresh(refreshJti);
            tokens.revoke(refreshJti, tokens.getRefreshTtl());
            String accessId = c.get("accessId", String.class);
            if (accessId != null) tokens.revoke(accessId);
        } catch (JwtException | IllegalArgumentException ignored) {
            // 令牌损坏或过期：本地会话由前端清理，Cookie 由控制器清除，无副作用
        }
    }

    /** 本人头像：学员写 t_student，教练经端口写 t_coach；仅图片，新头像保存成功后再清理旧文件。 */
    @Override
    @Transactional
    public AvatarView updateAvatar(Long userId, String role, MultipartFile file) {
        if (userId == null || role == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        if ("STUDENT".equals(role)) {
            StudentAccount row = mapper.selectById(userId);
            if (row == null) throw new BizException(ErrorCode.UNAUTHORIZED);
            PhotoUploadDTO up = photos.storeAvatar(userId, role, file);
            String old = row.getAvatarKey();
            mapper.update(null, Wrappers.<StudentAccount>lambdaUpdate()
                    .set(StudentAccount::getAvatarKey, up.getKey())
                    .set(StudentAccount::getUpdatedAt, LocalDateTime.now())
                    .eq(StudentAccount::getStudentId, userId));
            photos.deleteAvatar(old);
            return avatarView(up.getKey());
        }
        if ("COACH".equals(role)) {
            PhotoUploadDTO up = photos.storeAvatar(userId, role, file);
            String old = accounts.coachAvatarKey(userId);
            if (!accounts.updateCoachAvatar(userId, up.getKey())) {
                photos.deleteAvatar(up.getKey());
                throw new BizException(ErrorCode.FORBIDDEN_ROLE, "账号不存在或尚未通过审核，无法设置头像");
            }
            photos.deleteAvatar(old);
            return avatarView(up.getKey());
        }
        throw new BizException(ErrorCode.FORBIDDEN_ROLE, "仅学员和教练可设置头像");
    }

    @Override
    @Transactional
    public void removeAvatar(Long userId, String role) {
        if (userId == null || role == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        if ("STUDENT".equals(role)) {
            StudentAccount row = mapper.selectById(userId);
            if (row == null) throw new BizException(ErrorCode.UNAUTHORIZED);
            String old = row.getAvatarKey();
            mapper.update(null, Wrappers.<StudentAccount>lambdaUpdate()
                    .set(StudentAccount::getAvatarKey, null)
                    .set(StudentAccount::getUpdatedAt, LocalDateTime.now())
                    .eq(StudentAccount::getStudentId, userId));
            photos.deleteAvatar(old);
            return;
        }
        if ("COACH".equals(role)) {
            String old = accounts.coachAvatarKey(userId);
            if (!accounts.updateCoachAvatar(userId, null)) {
                throw new BizException(ErrorCode.FORBIDDEN_ROLE, "账号不存在或尚未通过审核，无法移除头像");
            }
            photos.deleteAvatar(old);
            return;
        }
        throw new BizException(ErrorCode.FORBIDDEN_ROLE, "仅学员和教练可设置头像");
    }

    private AvatarView avatarView(String key) {
        AvatarView v = new AvatarView();
        v.setAvatarKey(key);
        v.setAvatarUrl(key == null || key.isBlank() ? "" : photos.issueDownloadUrl(key));
        return v;
    }

    private TokenPairDTO issue(Long accountId, String role) {
        String accessJti = UUID.randomUUID().toString().replace("-", "");
        String refreshJti = UUID.randomUUID().toString().replace("-", "");
        TokenPairDTO dto = new TokenPairDTO();
        dto.setAccessToken(tokens.issueAccessToken(accountId, role, accessJti));
        dto.setRefreshToken(tokens.issueRefreshToken(accountId, role, refreshJti, accessJti));
        dto.setExpiresIn(tokens.getAccessTtl());
        dto.setRole(role);
        dto.setUserId(accountId);
        return dto;
    }
}
