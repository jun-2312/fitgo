package com.gs.fitgo.profile.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** 身体数据记录（t_body_metric）：学员定期记录体重/体脂/围度，用于趋势与对比。 */
@TableName("t_body_metric")
public class BodyMetric {
    @TableId(value = "metric_id", type = IdType.INPUT)
    private Long metricId;
    @TableField("student_id")
    private Long studentId;
    @TableField("record_date")
    private LocalDate recordDate;
    @TableField("weight_kg")
    private BigDecimal weightKg;
    @TableField("body_fat_pct")
    private BigDecimal bodyFatPct;
    @TableField("waist_cm")
    private BigDecimal waistCm;
    @TableField("chest_cm")
    private BigDecimal chestCm;
    @TableField("hip_cm")
    private BigDecimal hipCm;
    @TableField("arm_cm")
    private BigDecimal armCm;
    @TableField("thigh_cm")
    private BigDecimal thighCm;
    @TableField("note")
    private String note;
    @TableField("created_at")
    private LocalDateTime createdAt;
    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getMetricId() { return metricId; }
    public void setMetricId(Long v) { this.metricId = v; }
    public Long getStudentId() { return studentId; }
    public void setStudentId(Long v) { this.studentId = v; }
    public LocalDate getRecordDate() { return recordDate; }
    public void setRecordDate(LocalDate v) { this.recordDate = v; }
    public BigDecimal getWeightKg() { return weightKg; }
    public void setWeightKg(BigDecimal v) { this.weightKg = v; }
    public BigDecimal getBodyFatPct() { return bodyFatPct; }
    public void setBodyFatPct(BigDecimal v) { this.bodyFatPct = v; }
    public BigDecimal getWaistCm() { return waistCm; }
    public void setWaistCm(BigDecimal v) { this.waistCm = v; }
    public BigDecimal getChestCm() { return chestCm; }
    public void setChestCm(BigDecimal v) { this.chestCm = v; }
    public BigDecimal getHipCm() { return hipCm; }
    public void setHipCm(BigDecimal v) { this.hipCm = v; }
    public BigDecimal getArmCm() { return armCm; }
    public void setArmCm(BigDecimal v) { this.armCm = v; }
    public BigDecimal getThighCm() { return thighCm; }
    public void setThighCm(BigDecimal v) { this.thighCm = v; }
    public String getNote() { return note; }
    public void setNote(String v) { this.note = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime v) { this.updatedAt = v; }
}
