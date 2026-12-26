package com.gs.fitgo.common.api.dto;

import java.math.BigDecimal;

/** 打卡页「上次成绩」的单组明细（最近一次同动作的逐组重量 × 次数）。 */
public class LastPerformanceSet {

    public Integer setNo;
    public BigDecimal weightKg;
    public Integer reps;

    public Integer getSetNo() { return setNo; }
    public void setSetNo(Integer setNo) { this.setNo = setNo; }
    public BigDecimal getWeightKg() { return weightKg; }
    public void setWeightKg(BigDecimal weightKg) { this.weightKg = weightKg; }
    public Integer getReps() { return reps; }
    public void setReps(Integer reps) { this.reps = reps; }
}
