package com.gs.fitgo.profile.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** DT-02 个人画像与体测数据（含历史版本）；level_tag 由 FR-02.1 自动生成。 */
@TableName("t_profile")
public class ProfileRecord {

    @TableId(value = "profile_id", type = IdType.INPUT)
    private Long profileId;
    @TableField("student_id")
    private Long studentId;
    @TableField("height_cm")
    private BigDecimal heightCm;
    @TableField("weight_kg")
    private BigDecimal weightKg;
    @TableField("body_fat_pct")
    private BigDecimal bodyFatPct;
    @TableField("training_years")
    private BigDecimal trainingYears;
    @TableField("weekly_days")
    private Integer weeklyDays;
    @TableField("has_training_base")
    private Integer hasTrainingBase;
    @TableField("training_months")
    private Integer trainingMonths;
    @TableField("training_freq_per_week")
    private Integer trainingFreqPerWeek;
    @TableField("body_shape")
    private String bodyShape;
    @TableField("target_muscles")
    private String targetMuscles;
    @TableField("joint_flags")
    private String jointFlags;
    @TableField("health_limit")
    private String healthLimit;
    @TableField("level_tag")
    private String levelTag;
    @TableField("goal_tendency")
    private String goalTendency;
    @TableField("version_no")
    private Integer versionNo;
    @TableField("is_active")
    private Integer isActive;
    @TableField("created_at")
    private LocalDateTime createdAt;
    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getProfileId() { return profileId; }
    public void setProfileId(Long v) { this.profileId = v; }
    public Long getStudentId() { return studentId; }
    public void setStudentId(Long v) { this.studentId = v; }
    public BigDecimal getHeightCm() { return heightCm; }
    public void setHeightCm(BigDecimal v) { this.heightCm = v; }
    public BigDecimal getWeightKg() { return weightKg; }
    public void setWeightKg(BigDecimal v) { this.weightKg = v; }
    public BigDecimal getBodyFatPct() { return bodyFatPct; }
    public void setBodyFatPct(BigDecimal v) { this.bodyFatPct = v; }
    public BigDecimal getTrainingYears() { return trainingYears; }
    public void setTrainingYears(BigDecimal v) { this.trainingYears = v; }
    public Integer getWeeklyDays() { return weeklyDays; }
    public void setWeeklyDays(Integer v) { this.weeklyDays = v; }
    public Integer getHasTrainingBase() { return hasTrainingBase; }
    public void setHasTrainingBase(Integer v) { this.hasTrainingBase = v; }
    public Integer getTrainingMonths() { return trainingMonths; }
    public void setTrainingMonths(Integer v) { this.trainingMonths = v; }
    public Integer getTrainingFreqPerWeek() { return trainingFreqPerWeek; }
    public void setTrainingFreqPerWeek(Integer v) { this.trainingFreqPerWeek = v; }
    public String getBodyShape() { return bodyShape; }
    public void setBodyShape(String v) { this.bodyShape = v; }
    public String getTargetMuscles() { return targetMuscles; }
    public void setTargetMuscles(String v) { this.targetMuscles = v; }
    public String getJointFlags() { return jointFlags; }
    public void setJointFlags(String v) { this.jointFlags = v; }
    public String getHealthLimit() { return healthLimit; }
    public void setHealthLimit(String v) { this.healthLimit = v; }
    public String getLevelTag() { return levelTag; }
    public void setLevelTag(String v) { this.levelTag = v; }
    public String getGoalTendency() { return goalTendency; }
    public void setGoalTendency(String v) { this.goalTendency = v; }
    public Integer getVersionNo() { return versionNo; }
    public void setVersionNo(Integer v) { this.versionNo = v; }
    public Integer getIsActive() { return isActive; }
    public void setIsActive(Integer v) { this.isActive = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime v) { this.updatedAt = v; }
}
