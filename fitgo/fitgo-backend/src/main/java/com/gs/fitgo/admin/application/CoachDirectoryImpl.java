package com.gs.fitgo.admin.application;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gs.fitgo.admin.domain.CoachAccount;
import com.gs.fitgo.admin.repository.AdminMapper;
import com.gs.fitgo.common.api.dto.AccountView;
import com.gs.fitgo.common.api.dto.CoachView;
import com.gs.fitgo.common.port.AccountDirectory;
import com.gs.fitgo.common.port.CoachDirectory;
import com.gs.fitgo.common.photo.PhotoService;
import com.gs.fitgo.common.util.DesensitizeUtil;
import com.gs.fitgo.common.util.SnowflakeId;
import org.springframework.beans.factory.annotation.Value;
import java.time.LocalDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.ArrayList;
import java.util.List;

/** M-08 实现 M-09 端口：教练公开目录、账号定位与 C3 名额占用（t_coach 唯一写入模块）。 */
@Service
public class CoachDirectoryImpl implements CoachDirectory, AccountDirectory {
    private final AdminMapper mapper;
    private final PhotoService photos;
    private final int capacity;
    private final String adminPhone;
    private final String adminPasswordHash;

    public CoachDirectoryImpl(AdminMapper mapper, PhotoService photos,
                              @Value("${fitgo.limit.capacity}") int capacity,
                              @Value("${fitgo.admin.phone}") String adminPhone,
                              @Value("${fitgo.admin.password-hash:}") String adminPasswordHash) {
        this.mapper = mapper;
        this.photos = photos;
        this.capacity = capacity;
        this.adminPhone = adminPhone;
        this.adminPasswordHash = adminPasswordHash;
    }

    @Override
    @Transactional(readOnly = true)
    public List<CoachView> list(String specialty, boolean availableOnly) {
        List<CoachAccount> rows = mapper.selectList(Wrappers.<CoachAccount>lambdaQuery()
                .eq(CoachAccount::getCertStatus, "PASSED")
                .eq(availableOnly, CoachAccount::getServiceStatus, "AVAILABLE")
                .like(specialty != null && !specialty.isBlank(), CoachAccount::getSpecialty, specialty)
                .orderByAsc(CoachAccount::getCoachId));
        List<CoachView> out = new ArrayList<>();
        for (CoachAccount r : rows) out.add(view(r));
        return out;
    }

    @Override
    @Transactional(readOnly = true)
    public CoachView find(Long coachId) {
        CoachAccount r = coachId == null ? null : mapper.selectById(coachId);
        return r == null ? null : view(r);
    }

    @Override
    @Transactional(readOnly = true)
    public String passwordHashByDigest(String phoneDigest) {
        if (phoneDigest == null) return null;
        if (DesensitizeUtil.digest(adminPhone).equals(phoneDigest)) return adminPasswordHash;
        CoachAccount coach = mapper.selectOne(Wrappers.<CoachAccount>lambdaQuery()
                .eq(CoachAccount::getPhoneDigest, phoneDigest));
        return coach == null || !"PASSED".equals(coach.getCertStatus()) ? null : coach.getPasswordHash();
    }

    @Override
    @Transactional
    public boolean updatePasswordHash(String phoneDigest, String hash) {
        if (phoneDigest == null || hash == null) return false;
        // 管理员内置账号密码由配置管理，不支持在线重置
        if (DesensitizeUtil.digest(adminPhone).equals(phoneDigest)) return false;
        CoachAccount coach = mapper.selectOne(Wrappers.<CoachAccount>lambdaQuery()
                .eq(CoachAccount::getPhoneDigest, phoneDigest));
        if (coach == null) return false;
        coach.setPasswordHash(hash);
        return mapper.updateById(coach) == 1;
    }

    @Override
    @Transactional(readOnly = true)
    public String passwordHashByCoachId(Long coachId) {
        if (coachId == null) return null;
        CoachAccount coach = mapper.selectById(coachId);
        if (coach == null || !"PASSED".equals(coach.getCertStatus())) return null;
        return coach.getPasswordHash();
    }

    @Override
    @Transactional
    public boolean updatePasswordByCoachId(Long coachId, String hash) {
        if (coachId == null || hash == null) return false;
        CoachAccount coach = mapper.selectById(coachId);
        if (coach == null || !"PASSED".equals(coach.getCertStatus())) return false;
        coach.setPasswordHash(hash);
        return mapper.updateById(coach) == 1;
    }

    @Override
    @Transactional(readOnly = true)
    public String coachAvatarKey(Long coachId) {
        CoachAccount coach = coachId == null ? null : mapper.selectById(coachId);
        return coach == null ? null : coach.getAvatarKey();
    }

    @Override
    @Transactional
    public boolean updateCoachAvatar(Long coachId, String avatarKey) {
        if (coachId == null) return false;
        CoachAccount coach = mapper.selectById(coachId);
        if (coach == null || !"PASSED".equals(coach.getCertStatus())) return false;
        // lambdaUpdate 显式 set(null)：MyBatis-Plus updateById 默认忽略 null，无法移除头像
        mapper.update(null, Wrappers.<CoachAccount>lambdaUpdate()
                .set(CoachAccount::getAvatarKey, avatarKey)
                .set(CoachAccount::getUpdatedAt, LocalDateTime.now())
                .eq(CoachAccount::getCoachId, coachId));
        return true;
    }

    @Override
    @Transactional
    public Long createCoachApplication(String encryptedPhone, String phoneDigest, String passwordHash,
                                       String displayName, String certNo, String specialty,
                                       Integer yearsOfExp, String intro) {
        LocalDateTime now = LocalDateTime.now();
        CoachAccount c = new CoachAccount();
        c.setCoachId(SnowflakeId.next());
        c.setPhone(encryptedPhone);
        c.setPhoneDigest(phoneDigest);
        c.setPasswordHash(passwordHash);
        c.setDisplayName(displayName);
        c.setCertNo(certNo);
        c.setSpecialty(specialty);
        c.setYearsOfExp(yearsOfExp);
        c.setIntro(intro);
        c.setCertStatus("PENDING");        // 待管理员资质审核，审核前不可登录、不进学员教练列表
        c.setServiceStatus("UNAVAILABLE"); // 未通过资质审核，服务状态默认不可用
        c.setActiveStudentCnt(0);
        c.setCreatedAt(now);
        c.setUpdatedAt(now);
        mapper.insert(c);
        return c.getCoachId();
    }

    @Override
    @Transactional
    public boolean reserveCapacity(Long coachId, int cap) {
        return coachId != null && mapper.reserveCapacity(coachId, cap) == 1;
    }

    @Override
    @Transactional
    public void releaseCapacity(Long coachId) {
        if (coachId != null) mapper.releaseCapacity(coachId);
    }

    @Override
    @Transactional(readOnly = true)
    public AccountView findByDigest(String phoneDigest) {
        if (phoneDigest == null) return null;
        // 轻量审核后台的内置管理员账号（范围边界：不建独立后台运营平台）
        if (DesensitizeUtil.digest(adminPhone).equals(phoneDigest)) {
            AccountView admin = new AccountView();
            admin.setAccountId(9001L);
            admin.setRole("ADMIN");
            admin.setDisplayName("轻量审核后台");
            admin.setStatus("NORMAL");
            admin.setPhoneMasked(DesensitizeUtil.phone(adminPhone));
            return admin;
        }
        CoachAccount coach = mapper.selectOne(Wrappers.<CoachAccount>lambdaQuery()
                .eq(CoachAccount::getPhoneDigest, phoneDigest));
        if (coach == null || !"PASSED".equals(coach.getCertStatus())) return null;
        AccountView acc = new AccountView();
        acc.setAccountId(coach.getCoachId());
        acc.setRole("COACH");
        acc.setDisplayName(nameOf(coach));
        acc.setStatus("AVAILABLE".equals(coach.getServiceStatus()) ? "PASSED" : "UNAVAILABLE");
        acc.setPhoneMasked("****");
        return acc;
    }

    private static final ObjectMapper JSON = new ObjectMapper();

    private CoachView view(CoachAccount r) {
        CoachView v = new CoachView();
        v.setCoachId(r.getCoachId());
        v.setCertNo(r.getCertNo());
        v.setSpecialty(r.getSpecialty());
        v.setServiceStatus(r.getServiceStatus());
        v.setActiveStudentCnt(r.getActiveStudentCnt());
        v.setDisplayName(nameOf(r));
        // 教练个人中心维护、对学员公开的画像字段（不含手机号/密码/资质内部状态）
        String avatarKey = r.getAvatarKey();
        v.setAvatarUrl(avatarKey == null || avatarKey.isBlank() ? "" : photos.issueDownloadUrl(avatarKey));
        v.setYearsOfExp(r.getYearsOfExp());
        v.setIntro(r.getIntro());
        v.setSpecialtyTags(readTags(r.getSpecialtyTags()));
        v.setAudienceTags(readTags(r.getAudienceTags()));
        return v;
    }

    /** 标签以 JSON 数组存储；兼容早期逗号/顿号分隔的手填值。 */
    private static java.util.List<String> readTags(String json) {
        if (json == null || json.isBlank()) return new ArrayList<>();
        try {
            return JSON.readValue(json, new TypeReference<java.util.List<String>>() {});
        } catch (Exception e) {
            java.util.List<String> out = new ArrayList<>();
            for (String s : json.split("[,，、]")) if (!s.isBlank()) out.add(s.trim());
            return out;
        }
    }

    /** 对外展示名优先用真实姓名，缺名时降级为「教练 + 证书号」，不泄露手机号。 */
    private String nameOf(CoachAccount r) {
        String name = r.getDisplayName();
        return name != null && !name.isBlank() ? name : "教练 " + r.getCertNo();
    }
}
