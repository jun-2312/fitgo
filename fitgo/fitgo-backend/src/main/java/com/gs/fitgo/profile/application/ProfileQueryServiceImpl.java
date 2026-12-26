package com.gs.fitgo.profile.application;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.gs.fitgo.auth.application.AuthQueryService;
import com.gs.fitgo.common.api.dto.BasicInfoDTO;
import com.gs.fitgo.common.api.dto.GoalBaselineDTO;
import com.gs.fitgo.common.api.dto.PlanAdviceDTO;
import com.gs.fitgo.common.api.dto.ProfileDTO;
import com.gs.fitgo.common.util.AesEncryptor;
import com.gs.fitgo.profile.domain.GoalBaseline;
import com.gs.fitgo.profile.domain.ProfileRecord;
import com.gs.fitgo.profile.repository.BaselineMapper;
import com.gs.fitgo.profile.repository.ProfileMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
public class ProfileQueryServiceImpl implements ProfileQueryService {
    private final ProfileMapper profiles;
    private final BaselineMapper baselines;
    private final AesEncryptor aes;
    private final PlanAdviceCalculator advice;
    private final AuthQueryService accounts;

    public ProfileQueryServiceImpl(ProfileMapper profiles, BaselineMapper baselines, AesEncryptor aes,
                                   PlanAdviceCalculator advice, AuthQueryService accounts) {
        this.profiles = profiles;
        this.baselines = baselines;
        this.aes = aes;
        this.advice = advice;
        this.accounts = accounts;
    }

    @Override
    public ProfileDTO myProfile(Long studentId) { return toDto(active(studentId)); }

    @Override
    public GoalBaselineDTO myBaseline(Long studentId) {
        GoalBaseline b = baselines.selectOne(Wrappers.<GoalBaseline>lambdaQuery()
                .eq(GoalBaseline::getStudentId, studentId).eq(GoalBaseline::getIsActive, 1));
        if (b == null) return null;
        GoalBaselineDTO d = new GoalBaselineDTO();
        d.setGoalType(b.getGoalType());
        d.setTargetValue(b.getTargetValue());
        d.setExpectedWeeks(b.getExpectedWeeks());
        d.setBaselineAt(b.getBaselineAt() == null ? "" : b.getBaselineAt().toString());
        return d;
    }

    @Override
    public ProfileDTO coachView(Long studentId) { return toDto(active(studentId)); }

    @Override
    public PlanAdviceDTO planAdvice(Long studentId) {
        ProfileRecord p = active(studentId);
        if (p == null) return null;
        return advice.calculate(p.getStudentId(), p.getLevelTag(), p.getTrainingMonths(),
                p.getTrainingFreqPerWeek(), decodeJoints(p.getJointFlags()),
                splitMuscles(p.getTargetMuscles()), p.getBodyShape(), p.getWeeklyDays());
    }

    private ProfileRecord active(Long studentId) {
        return profiles.selectOne(Wrappers.<ProfileRecord>lambdaQuery()
                .eq(ProfileRecord::getStudentId, studentId).eq(ProfileRecord::getIsActive, 1));
    }

    private ProfileDTO toDto(ProfileRecord p) {
        if (p == null) return null;
        ProfileDTO d = new ProfileDTO();
        d.setStudentId(p.getStudentId());
        d.setLevelTag(p.getLevelTag());
        d.setGoalTendency(p.getGoalTendency());
        d.setWeeklyDays(p.getWeeklyDays());
        d.setVersionNo(p.getVersionNo());
        d.setHeightCm(p.getHeightCm());
        d.setWeightKg(p.getWeightKg());
        d.setBodyFatPct(p.getBodyFatPct());
        d.setTrainingYears(p.getTrainingYears());
        d.setHasTrainingBase(p.getHasTrainingBase() != null && p.getHasTrainingBase() == 1);
        d.setTrainingMonths(p.getTrainingMonths());
        d.setTrainingFreqPerWeek(p.getTrainingFreqPerWeek());
        d.setBodyShape(p.getBodyShape());
        d.setTargetMuscles(splitMuscles(p.getTargetMuscles()));
        d.setJointFlags(decodeJoints(p.getJointFlags()));
        BasicInfoDTO who = accounts.basicInfo(p.getStudentId());
        if (who != null) {
            d.setRealName(who.getRealName());
            d.setNickname(who.getNickname());
            d.setGender(who.getGender());
            d.setAge(who.getAge());
        }
        return d;
    }

    private List<String> splitMuscles(String raw) {
        if (raw == null || raw.isBlank()) return List.of();
        return java.util.Arrays.stream(raw.split(",")).map(String::trim)
                .filter(s -> !s.isEmpty()).collect(java.util.stream.Collectors.toList());
    }

    /** 关节限制为加密存储，读取时解密；解密失败按「未填」处理，不阻断画像查询。 */
    private Map<String, String> decodeJoints(String cipher) {
        if (cipher == null || cipher.isBlank()) return Map.of();
        try {
            String plain = aes.decrypt(cipher);
            Map<String, String> out = new java.util.LinkedHashMap<>();
            for (String part : plain.split(",")) {
                String[] kv = part.split(":");
                if (kv.length == 2 && !kv[0].isBlank() && !kv[1].isBlank()) out.put(kv[0].trim(), kv[1].trim());
            }
            return out;
        } catch (Exception e) {
            return Map.of();
        }
    }
}
