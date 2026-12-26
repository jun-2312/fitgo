package com.gs.fitgo.admin.application;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gs.fitgo.admin.domain.CoachAccount;
import com.gs.fitgo.admin.repository.AdminMapper;
import com.gs.fitgo.common.api.dto.CoachProfileDTO;
import com.gs.fitgo.common.api.dto.CoachProfileView;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.common.photo.PhotoService;
import com.gs.fitgo.common.util.DesensitizeUtil;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/** 教练个人资料读写：姓名、证书号、资质状态由管理员维护，这里只允许改画像类字段。 */
@Service
public class CoachProfileServiceImpl implements CoachProfileService {

    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final int MAX_TAGS = 6;
    private static final int MAX_TAG_LEN = 20;
    private static final ObjectMapper JSON = new ObjectMapper();

    private final AdminMapper mapper;
    private final PhotoService photos;

    public CoachProfileServiceImpl(AdminMapper mapper, PhotoService photos) {
        this.mapper = mapper;
        this.photos = photos;
    }

    @Override
    @Transactional(readOnly = true)
    public CoachProfileView get(Long coachId) {
        CoachAccount c = coachId == null ? null : mapper.selectById(coachId);
        if (c == null) throw new BizException(ErrorCode.PARAM_INVALID, "教练不存在");
        return view(c);
    }

    @Override
    @Transactional
    public CoachProfileView save(Long coachId, CoachProfileDTO dto) {
        CoachAccount c = coachId == null ? null : mapper.selectById(coachId);
        if (c == null) throw new BizException(ErrorCode.PARAM_INVALID, "教练不存在");
        if (dto == null) throw new BizException(ErrorCode.PARAM_INVALID, "没有要保存的内容");

        if (dto.getYearsOfExp() != null && (dto.getYearsOfExp() < 0 || dto.getYearsOfExp() > 60))
            throw new BizException(ErrorCode.PARAM_INVALID, "从业年限取 0-60");
        String intro = dto.getIntro() == null ? null : dto.getIntro().trim();
        if (intro != null && intro.length() > 500)
            throw new BizException(ErrorCode.PARAM_INVALID, "个人简介不超过 500 字");
        List<String> tags = normalize(dto.getSpecialtyTags(), "擅长领域");
        List<String> audience = normalize(dto.getAudienceTags(), "擅长人群");

        c.setYearsOfExp(dto.getYearsOfExp());
        c.setIntro(intro == null || intro.isEmpty() ? null : intro);
        c.setSpecialtyTags(write(tags));
        c.setAudienceTags(write(audience));
        // 展示列：与标签保持一致，空标签时保留原值（管理员可能手工填过）
        if (!tags.isEmpty()) {
            String join = String.join("、", tags);
            c.setSpecialty(join.length() > 100 ? join.substring(0, 100) : join);
        }
        c.setUpdatedAt(LocalDateTime.now());
        mapper.updateById(c);
        return view(c);
    }

    private static List<String> normalize(List<String> raw, String label) {
        LinkedHashSet<String> set = new LinkedHashSet<>();
        if (raw != null) {
            for (String s : raw) {
                if (s == null) continue;
                String v = s.trim();
                if (v.isEmpty()) continue;
                if (v.length() > MAX_TAG_LEN)
                    throw new BizException(ErrorCode.PARAM_INVALID, label + "单项不超过 " + MAX_TAG_LEN + " 字");
                set.add(v);
            }
        }
        if (set.size() > MAX_TAGS)
            throw new BizException(ErrorCode.PARAM_INVALID, label + "最多 " + MAX_TAGS + " 项");
        return new ArrayList<>(set);
    }

    private static String write(List<String> tags) {
        if (tags == null || tags.isEmpty()) return null;
        try {
            return JSON.writeValueAsString(tags);
        } catch (Exception e) {
            throw new BizException(ErrorCode.PARAM_INVALID, "标签格式不合法");
        }
    }

    private static List<String> read(String json) {
        if (json == null || json.isBlank()) return new ArrayList<>();
        try {
            return JSON.readValue(json, new TypeReference<List<String>>() {});
        } catch (Exception e) {
            // 兼容早期以逗号/顿号分隔的手填值
            List<String> out = new ArrayList<>();
            for (String s : json.split("[,，、]")) {
                if (!s.isBlank()) out.add(s.trim());
            }
            return out;
        }
    }

    private CoachProfileView view(CoachAccount c) {
        CoachProfileView v = new CoachProfileView();
        v.setCoachId(c.getCoachId());
        v.setDisplayName(c.getDisplayName());
        // 早期种子/桩数据不是真实手机号，直接标「未绑定」，不要脱敏成 stu****1001 这种假号码
        String phone = c.getPhone();
        v.setPhoneMasked(phone == null || !phone.matches("^\\d{11}$")
                ? "未绑定实体号" : DesensitizeUtil.phone(phone));
        v.setCertNo(c.getCertNo());
        v.setCertStatus(c.getCertStatus());
        v.setServiceStatus(c.getServiceStatus());
        v.setActiveStudentCnt(c.getActiveStudentCnt());
        v.setSpecialty(c.getSpecialty());
        v.setYearsOfExp(c.getYearsOfExp());
        v.setIntro(c.getIntro());
        String avatarKey = c.getAvatarKey();
        v.setAvatarKey(avatarKey);
        v.setAvatarUrl(avatarKey == null || avatarKey.isBlank() ? "" : photos.issueDownloadUrl(avatarKey));
        List<String> tags = read(c.getSpecialtyTags());
        v.setSpecialtyTags(tags);
        v.setAudienceTags(read(c.getAudienceTags()));
        v.setUpdatedAt(c.getUpdatedAt() == null ? "" : c.getUpdatedAt().format(TS));
        return v;
    }
}
