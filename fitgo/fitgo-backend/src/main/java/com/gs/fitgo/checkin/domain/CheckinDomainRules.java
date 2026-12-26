package com.gs.fitgo.checkin.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 打卡领域规则（M-05 枢纽）：Epley 1RM 估算与训练容量 Σ(重量×次数)，对应 FR-13 关键技术点。
 * 入参校验口径：weightKg 0～500、reps 1～100、rpe 0.0～10.0；样本不足时标注，不作强度结论。
 */
public final class CheckinDomainRules {

    /** 估算 1RM 的正式组次数上限：Epley 公式在 10 次以上误差放大，仅 1~10 次纳入曲线与最佳成绩。 */
    public static final int E1RM_MAX_REPS = 10;

    private CheckinDomainRules() {}

    /** Epley 1RM 有效组门槛：负重 > 0、1~E1RM_MAX_REPS 次、RPE ≥ 6；与成绩进步曲线完全同口径。 */
    public static boolean isE1rmEligible(BigDecimal weightKg, Integer reps, BigDecimal rpe) {
        return weightKg != null && weightKg.compareTo(BigDecimal.ZERO) > 0
                && reps != null && reps >= 1 && reps <= E1RM_MAX_REPS
                && rpe != null && rpe.compareTo(BigDecimal.valueOf(6)) >= 0;
    }

    /** Epley 公式 1RM = w × (1 + reps / 30)，reps > 1 时有效。 */
    public static BigDecimal epley1Rm(BigDecimal weightKg, int reps) {
        if (reps <= 1 || weightKg == null) return weightKg;
        return weightKg.multiply(BigDecimal.ONE.add(
                BigDecimal.valueOf(reps).divide(BigDecimal.valueOf(30), 4, RoundingMode.HALF_UP)))
                .setScale(1, RoundingMode.HALF_UP);
    }

    /** 训练容量 = Σ(重量 × 次数)。 */
    public static BigDecimal volume(BigDecimal weightKg, int reps) {
        return weightKg.multiply(BigDecimal.valueOf(reps)).setScale(1, RoundingMode.HALF_UP);
    }
}
