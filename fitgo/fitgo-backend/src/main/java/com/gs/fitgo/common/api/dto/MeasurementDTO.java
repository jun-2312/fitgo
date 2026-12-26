package com.gs.fitgo.common.api.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** 共享契约 DTO（概要设计 5.2），字段与 frontend/src/types/dto.ts 逐项对应。 */
public class MeasurementDTO {

    public BigDecimal heightCm;
    public BigDecimal weightKg;
    public BigDecimal bodyFatPct;
    public BigDecimal trainingYears;
    public Integer weeklyDays;
    /** 是否有系统训练基础；false 时 trainingMonths 记 0。 */
    public Boolean hasTrainingBase;
    /** 累计系统训练时长（月），前端由「天/月/年」折算后提交。 */
    public Integer trainingMonths;
    /** 近 3 个月实际训练频率（天/周）。 */
    public Integer trainingFreqPerWeek;
    /** 体型自评：RECTANGLE/PEAR/HOURGLASS/APPLE/UNKNOWN（选填，仅作参考）。 */
    public String bodyShape;
    /** 目标肌群，有序（第 1 项优先），最多 3 项：CHEST/BACK/SHOULDER/ARM/CORE/GLUTE/LEG。 */
    public List<String> targetMuscles;
    /** 关节/部位限制，键为部位码、值为程度码；ENUM 校验通过后才落库，且须单独同意。 */
    public Map<String, String> jointFlags;
    public String healthLimit;
    public String goalType;
    public Integer expectedWeeks;
    public Boolean healthConsent;

    public BigDecimal getHeightCm() { return heightCm; }
    public void setHeightCm(BigDecimal heightCm) { this.heightCm = heightCm; }
    public BigDecimal getWeightKg() { return weightKg; }
    public void setWeightKg(BigDecimal weightKg) { this.weightKg = weightKg; }
    public BigDecimal getBodyFatPct() { return bodyFatPct; }
    public void setBodyFatPct(BigDecimal bodyFatPct) { this.bodyFatPct = bodyFatPct; }
    public BigDecimal getTrainingYears() { return trainingYears; }
    public void setTrainingYears(BigDecimal trainingYears) { this.trainingYears = trainingYears; }
    public Integer getWeeklyDays() { return weeklyDays; }
    public void setWeeklyDays(Integer weeklyDays) { this.weeklyDays = weeklyDays; }
    public Boolean getHasTrainingBase() { return hasTrainingBase; }
    public void setHasTrainingBase(Boolean v) { this.hasTrainingBase = v; }
    public Integer getTrainingMonths() { return trainingMonths; }
    public void setTrainingMonths(Integer v) { this.trainingMonths = v; }
    public Integer getTrainingFreqPerWeek() { return trainingFreqPerWeek; }
    public void setTrainingFreqPerWeek(Integer v) { this.trainingFreqPerWeek = v; }
    public String getBodyShape() { return bodyShape; }
    public void setBodyShape(String v) { this.bodyShape = v; }
    public List<String> getTargetMuscles() { return targetMuscles; }
    public void setTargetMuscles(List<String> v) { this.targetMuscles = v; }
    public Map<String, String> getJointFlags() { return jointFlags; }
    public void setJointFlags(Map<String, String> v) { this.jointFlags = v; }
    public String getHealthLimit() { return healthLimit; }
    public void setHealthLimit(String healthLimit) { this.healthLimit = healthLimit; }
    public String getGoalType() { return goalType; }
    public void setGoalType(String goalType) { this.goalType = goalType; }
    public Integer getExpectedWeeks() { return expectedWeeks; }
    public void setExpectedWeeks(Integer expectedWeeks) { this.expectedWeeks = expectedWeeks; }
    public Boolean getHealthConsent() { return healthConsent; }
    public void setHealthConsent(Boolean healthConsent) { this.healthConsent = healthConsent; }
}
