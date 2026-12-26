package com.gs.fitgo.checkin.application;

import com.gs.fitgo.common.annotation.GrantType;
import com.gs.fitgo.common.api.dto.ExerciseCurveExercise;
import com.gs.fitgo.common.api.dto.PlanAdviceDTO;
import com.gs.fitgo.common.port.GrantPolicy;
import com.gs.fitgo.common.port.LoadAdviceProvider;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 计划建议的目标重量联动：用近 84 天最佳估算 1RM 派生「参考起始重量」（≈75% 1RM，圆整到 2.5 kg）。
 * 只在学员开启「打卡明细」授权时读取成绩曲线；系统不做自动处方，教练可全部改写。
 */
@Service
public class LoadAdviceProviderImpl implements LoadAdviceProvider {

    private final CheckinQueryService checkins;
    private final GrantPolicy grantPolicy;

    public LoadAdviceProviderImpl(CheckinQueryService checkins, GrantPolicy grantPolicy) {
        this.checkins = checkins;
        this.grantPolicy = grantPolicy;
    }

    @Override
    public void enrich(PlanAdviceDTO dto, Long studentId, Long coachId) {
        if (dto == null || studentId == null) return;
        Long rel = coachId == null ? null : grantPolicy.servingRelationId(coachId, studentId);
        if (rel == null || !grantPolicy.isGranted(rel, GrantType.CHECKIN_DETAIL)) {
            dto.setLoadNote("学员开启「打卡明细」授权后，这里会按历史最佳估算 1RM 给出各动作的目标重量参考");
            return;
        }
        var curve = checkins.exerciseCurve(studentId, 84);
        if (curve == null || curve.getExercises() == null || curve.getExercises().isEmpty()) {
            dto.setLoadNote("暂无可用于估算 1RM 的历史正式组；先完成 1–10 次、RPE ≥ 6 的负重打卡后再看目标重量建议");
            return;
        }
        for (ExerciseCurveExercise item : curve.getExercises()) {
            PlanAdviceDTO.LoadSuggestion s = new PlanAdviceDTO.LoadSuggestion();
            s.setExerciseName(item.getExerciseName());
            var best = item.getBest();
            if ("REPS".equals(item.getMetricType())) {
                s.setBestReps(best == null || best.getReps() == null ? null : best.getReps());
                s.setNote("自重动作：以最近最佳有效次数 " + s.getBestReps() + " 次为基准，下块目标 +1~2 次");
            } else if (best != null && best.getE1rmKg() != null) {
                BigDecimal raw = best.getE1rmKg().multiply(new BigDecimal("0.75"));
                BigDecimal rounded = raw.divide(new BigDecimal("2.5"), 0, RoundingMode.HALF_UP)
                        .multiply(new BigDecimal("2.5")).max(new BigDecimal("2.5"));
                s.setBestE1rmKg(best.getE1rmKg());
                s.setSuggestedWeightKg(rounded);
                s.setNote("按最佳估算 1RM " + best.getE1rmKg() + " kg 的 ≈75% 圆整到 2.5 kg；以动作不变形、RIR 2~3 为准");
            }
            if (s.getBestE1rmKg() != null || s.getBestReps() != null) dto.getLoadSuggestions().add(s);
        }
        dto.setLoadNote("基于近 84 天最佳成绩派生（负重 ≈75% 估算 1RM，自重按次数递进），仅作起始重量参考，教练按动作质量与恢复状态调整");
    }
}
