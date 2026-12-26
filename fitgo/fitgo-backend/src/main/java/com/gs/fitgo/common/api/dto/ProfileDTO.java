package com.gs.fitgo.common.api.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** 共享契约 DTO（概要设计 5.2），字段与 frontend/src/types/dto.ts 逐项对应。 */
public class ProfileDTO {

    public Long studentId;
    public String levelTag;
    public String goalTendency;
    public Integer weeklyDays;
    public Integer versionNo;
    public BigDecimal heightCm;
    public BigDecimal weightKg;
    public BigDecimal bodyFatPct;
    public BigDecimal trainingYears;
    public Boolean hasTrainingBase;
    public Integer trainingMonths;
    public Integer trainingFreqPerWeek;
    public String bodyShape;
    public List<String> targetMuscles;
    public Map<String, String> jointFlags;
    /** 来自 t_student 的身份信息：教练编制计划时需要知道性别与年龄，但不属于体测版本。 */
    public String realName;
    public String nickname;
    public String gender;
    public Integer age;

    public String getRealName() { return realName; }
    public void setRealName(String v) { this.realName = v; }
    public String getNickname() { return nickname; }
    public void setNickname(String v) { this.nickname = v; }
    public String getGender() { return gender; }
    public void setGender(String v) { this.gender = v; }
    public Integer getAge() { return age; }
    public void setAge(Integer v) { this.age = v; }

    public Long getStudentId() { return studentId; }
    public void setStudentId(Long studentId) { this.studentId = studentId; }
    public String getLevelTag() { return levelTag; }
    public void setLevelTag(String levelTag) { this.levelTag = levelTag; }
    public String getGoalTendency() { return goalTendency; }
    public void setGoalTendency(String goalTendency) { this.goalTendency = goalTendency; }
    public Integer getWeeklyDays() { return weeklyDays; }
    public void setWeeklyDays(Integer weeklyDays) { this.weeklyDays = weeklyDays; }
    public Integer getVersionNo() { return versionNo; }
    public void setVersionNo(Integer versionNo) { this.versionNo = versionNo; }
    public BigDecimal getHeightCm() { return heightCm; }
    public void setHeightCm(BigDecimal heightCm) { this.heightCm = heightCm; }
    public BigDecimal getWeightKg() { return weightKg; }
    public void setWeightKg(BigDecimal weightKg) { this.weightKg = weightKg; }
    public BigDecimal getBodyFatPct() { return bodyFatPct; }
    public void setBodyFatPct(BigDecimal bodyFatPct) { this.bodyFatPct = bodyFatPct; }
    public BigDecimal getTrainingYears() { return trainingYears; }
    public void setTrainingYears(BigDecimal trainingYears) { this.trainingYears = trainingYears; }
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
}
