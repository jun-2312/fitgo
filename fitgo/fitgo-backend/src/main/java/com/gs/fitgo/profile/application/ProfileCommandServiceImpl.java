package com.gs.fitgo.profile.application;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.gs.fitgo.common.api.dto.MeasurementDTO;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.common.util.AesEncryptor;
import com.gs.fitgo.common.util.SnowflakeId;
import com.gs.fitgo.profile.domain.GoalBaseline;
import com.gs.fitgo.profile.domain.ProfileRecord;
import com.gs.fitgo.profile.repository.BaselineMapper;
import com.gs.fitgo.profile.repository.ProfileMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** FR-02 / FR-02.1：体测汇聚为画像标签；健康限制仅作降强度提示，不构成医学诊断。 */
@Service
public class ProfileCommandServiceImpl implements ProfileCommandService {
    private static final Set<String> GOAL_TYPES = Set.of("FAT_LOSS", "MUSCLE_GAIN", "CONDITIONING", "HABIT");
    /** 体型自评：仅作训练偏好参考，不用于判断局部减脂。 */
    private static final Set<String> BODY_SHAPES = Set.of("RECTANGLE", "PEAR", "HOURGLASS", "APPLE", "UNKNOWN");
    /** 目标肌群码。 */
    private static final Set<String> MUSCLES = Set.of("CHEST", "BACK", "SHOULDER", "ARM", "CORE", "GLUTE", "LEG");
    /** 关节/部位码。 */
    private static final Set<String> JOINTS = Set.of("KNEE", "LOW_BACK", "SHOULDER", "ELBOW", "WRIST", "HIP", "ANKLE", "NECK");
    /** 限制程度：偶有不适 / 有明确诊断或旧伤 / 术后康复期。 */
    private static final Set<String> JOINT_LEVELS = Set.of("MILD", "INJURY", "POST_OP");
    private final ProfileMapper profiles;
    private final BaselineMapper baselines;
    private final AesEncryptor aes;

    public ProfileCommandServiceImpl(ProfileMapper profiles, BaselineMapper baselines, AesEncryptor aes) {
        this.profiles = profiles;
        this.baselines = baselines;
        this.aes = aes;
    }

    @Override
    @Transactional
    public Map<String, Object> submitMeasurements(Long studentId, MeasurementDTO dto) {
        if (dto == null) throw new BizException(ErrorCode.PARAM_INVALID);
        range(dto.getHeightCm(), BigDecimal.valueOf(100), BigDecimal.valueOf(250), "身高");
        range(dto.getWeightKg(), BigDecimal.valueOf(20), BigDecimal.valueOf(300), "体重");
        range(dto.getBodyFatPct(), BigDecimal.valueOf(3), BigDecimal.valueOf(60), "体脂率");
        range(dto.getTrainingYears(), BigDecimal.ZERO, BigDecimal.valueOf(60), "训练年限");
        if (dto.getWeeklyDays() != null && (dto.getWeeklyDays() < 1 || dto.getWeeklyDays() > 7)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "每周可用天数 1-7");
        }
        if (dto.getExpectedWeeks() != null && (dto.getExpectedWeeks() < 1 || dto.getExpectedWeeks() > 52)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "期望周期 1-52");
        }
        if (dto.getGoalType() != null && !GOAL_TYPES.contains(dto.getGoalType())) {
            throw new BizException(ErrorCode.PARAM_INVALID, "未知目标类型");
        }
        if (dto.getTrainingMonths() != null && (dto.getTrainingMonths() < 0 || dto.getTrainingMonths() > 720)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "累计训练时长 0-720 个月");
        }
        if (dto.getTrainingFreqPerWeek() != null
                && (dto.getTrainingFreqPerWeek() < 0 || dto.getTrainingFreqPerWeek() > 7)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "习惯训练频率 0-7 天/周");
        }
        if (dto.getBodyShape() != null && !BODY_SHAPES.contains(dto.getBodyShape())) {
            throw new BizException(ErrorCode.PARAM_INVALID, "未知体型选项");
        }
        List<String> muscles = normalizeMuscles(dto.getTargetMuscles());
        Map<String, String> joints = normalizeJoints(dto.getJointFlags());
        if (!joints.isEmpty() && !Boolean.TRUE.equals(dto.getHealthConsent())) {
            throw new BizException(ErrorCode.PARAM_INVALID, "填写关节/伤病情况须先勾选「单独同意记录健康限制」");
        }
        LocalDateTime now = LocalDateTime.now();
        List<ProfileRecord> history = profiles.selectList(Wrappers.<ProfileRecord>lambdaQuery()
                .eq(ProfileRecord::getStudentId, studentId));
        int nextVersion = history.stream().map(ProfileRecord::getVersionNo)
                .filter(java.util.Objects::nonNull).mapToInt(Integer::intValue).max().orElse(0) + 1;
        for (ProfileRecord old : history) {
            if (old.getIsActive() != null && old.getIsActive() == 1) {
                old.setIsActive(0);
                old.setUpdatedAt(now);
                profiles.updateById(old);
            }
        }
        ProfileRecord p = new ProfileRecord();
        p.setProfileId(SnowflakeId.next());
        p.setStudentId(studentId);
        p.setHeightCm(dto.getHeightCm());
        p.setWeightKg(dto.getWeightKg());
        p.setBodyFatPct(dto.getBodyFatPct());
        p.setTrainingYears(dto.getTrainingYears());
        p.setWeeklyDays(dto.getWeeklyDays());
        // 训练基础：以「累计月数 + 近 3 个月频率」为准，年限字段由月数折算保留兼容
        Integer months = dto.getTrainingMonths();
        if (Boolean.FALSE.equals(dto.getHasTrainingBase())) months = 0;
        if (months == null && dto.getTrainingYears() != null) {
            months = dto.getTrainingYears().multiply(BigDecimal.valueOf(12))
                    .setScale(0, java.math.RoundingMode.HALF_UP).intValue();
        }
        if (months != null) {
            p.setTrainingMonths(months);
            p.setTrainingYears(BigDecimal.valueOf(months)
                    .divide(BigDecimal.valueOf(12), 1, java.math.RoundingMode.HALF_UP));
        } else {
            p.setTrainingYears(dto.getTrainingYears());
        }
        p.setHasTrainingBase(dto.getHasTrainingBase() != null ? (dto.getHasTrainingBase() ? 1 : 0)
                : (months != null && months > 0 ? 1 : null));
        Integer freq = dto.getTrainingFreqPerWeek() != null ? dto.getTrainingFreqPerWeek() : dto.getWeeklyDays();
        p.setTrainingFreqPerWeek(freq);
        p.setBodyShape(dto.getBodyShape());
        p.setTargetMuscles(muscles.isEmpty() ? null : String.join(",", muscles));
        // 关节/伤病与健康限制同属敏感数据：须单独同意后才加密落库，仅作提示，不构成诊断
        if (Boolean.TRUE.equals(dto.getHealthConsent()) && !joints.isEmpty()) {
            String encoded = joints.entrySet().stream()
                    .map(e -> e.getKey() + ":" + e.getValue())
                    .collect(java.util.stream.Collectors.joining(","));
            try { p.setJointFlags(aes.encrypt(encoded)); }
            catch (Exception e) { throw new BizException(ErrorCode.INTERNAL_ERROR, "关节情况加密失败"); }
        }
        // 健康限制须单独同意后才有值；仅作降强度提示，不构成诊断结论
        if (Boolean.TRUE.equals(dto.getHealthConsent()) && dto.getHealthLimit() != null
                && !dto.getHealthLimit().isBlank()) {
            try { p.setHealthLimit(aes.encrypt(dto.getHealthLimit())); }
            catch (Exception e) { throw new BizException(ErrorCode.INTERNAL_ERROR, "健康限制加密失败"); }
        }
        p.setLevelTag(levelTag(months, freq));
        p.setGoalTendency(goalTendency(dto.getGoalType()));
        p.setVersionNo(nextVersion);
        p.setIsActive(1);
        p.setCreatedAt(now);
        p.setUpdatedAt(now);
        profiles.insert(p);

        Long baselineId = null;
        if (dto.getGoalType() != null) {
            List<GoalBaseline> oldBaselines = baselines.selectList(Wrappers.<GoalBaseline>lambdaQuery()
                    .eq(GoalBaseline::getStudentId, studentId).eq(GoalBaseline::getIsActive, 1));
            Long from = oldBaselines.isEmpty() ? null : oldBaselines.get(0).getBaselineId();
            for (GoalBaseline old : oldBaselines) {
                old.setIsActive(0);
                old.setUpdatedAt(now);
                baselines.updateById(old);
            }
            GoalBaseline b = new GoalBaseline();
            b.setBaselineId(SnowflakeId.next());
            b.setStudentId(studentId);
            b.setGoalType(dto.getGoalType());
            b.setTargetValue(dto.getWeightKg());
            b.setExpectedWeeks(dto.getExpectedWeeks() == null ? 12 : dto.getExpectedWeeks());
            b.setBaselineAt(now);
            b.setIsActive(1);
            b.setCalibratedFrom(from);
            b.setCreatedAt(now);
            b.setUpdatedAt(now);
            baselines.insert(b);
            baselineId = b.getBaselineId();
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("profileId", p.getProfileId());
        out.put("baselineId", baselineId);
        out.put("levelTag", p.getLevelTag());
        out.put("goalTendency", p.getGoalTendency());
        out.put("versionNo", p.getVersionNo());
        return out;
    }

    /** FR-02.1 训练水平标签：以累计训练月数为主，当前频率作修正（频率 ≥4 才认高级）。 */
    private String levelTag(Integer months, Integer freq) {
        int m = months == null ? 0 : months;
        int f = freq == null ? 0 : freq;
        if (m < 6) return "初级";
        if (m >= 24 && f >= 4) return "高级";
        return "中级";
    }

    /** 目标肌群去重、保序、最多 3 项；顺序即优先级。 */
    private List<String> normalizeMuscles(List<String> in) {
        if (in == null) return List.of();
        List<String> out = new java.util.ArrayList<>();
        for (String m : in) {
            if (m == null || m.isBlank()) continue;
            String code = m.trim().toUpperCase();
            if (!MUSCLES.contains(code)) throw new BizException(ErrorCode.PARAM_INVALID, "未知目标肌群：" + m);
            if (!out.contains(code)) out.add(code);
        }
        if (out.size() > 3) throw new BizException(ErrorCode.PARAM_INVALID, "目标肌群最多选 3 个");
        return out;
    }

    /** 关节限制只记「有情况」的部位，正常项不落库，避免无意义敏感数据。 */
    private Map<String, String> normalizeJoints(Map<String, String> in) {
        if (in == null || in.isEmpty()) return Map.of();
        Map<String, String> out = new LinkedHashMap<>();
        for (Map.Entry<String, String> e : in.entrySet()) {
            String k = e.getKey() == null ? "" : e.getKey().trim().toUpperCase();
            String v = e.getValue() == null ? "" : e.getValue().trim().toUpperCase();
            if (v.isEmpty() || "NONE".equals(v)) continue;
            if (!JOINTS.contains(k)) throw new BizException(ErrorCode.PARAM_INVALID, "未知部位：" + e.getKey());
            if (!JOINT_LEVELS.contains(v)) throw new BizException(ErrorCode.PARAM_INVALID, "未知限制程度：" + e.getValue());
            out.put(k, v);
        }
        return out;
    }

    private String goalTendency(String goalType) {
        if (goalType == null) return null;
        return switch (goalType) {
            case "MUSCLE_GAIN" -> "增肌";
            case "FAT_LOSS" -> "减脂";
            case "CONDITIONING" -> "体能提升";
            case "HABIT" -> "习惯养成";
            default -> null;
        };
    }

    private void range(BigDecimal v, BigDecimal min, BigDecimal max, String label) {
        if (v != null && (v.compareTo(min) < 0 || v.compareTo(max) > 0)) {
            throw new BizException(ErrorCode.PARAM_INVALID, label + "超出允许范围");
        }
    }
}
