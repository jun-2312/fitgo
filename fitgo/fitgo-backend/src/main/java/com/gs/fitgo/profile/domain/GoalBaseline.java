package com.gs.fitgo.profile.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** DT-03 目标基线（每人 1 条生效 + 历史），校准不覆盖原记录。 */
@TableName("t_goal_baseline")
public class GoalBaseline {

    @TableId(value = "baseline_id", type = IdType.INPUT)
    private Long baselineId;
    @TableField("student_id")
    private Long studentId;
    @TableField("goal_type")
    private String goalType;
    @TableField("target_value")
    private BigDecimal targetValue;
    @TableField("expected_weeks")
    private Integer expectedWeeks;
    @TableField("baseline_at")
    private LocalDateTime baselineAt;
    @TableField("is_active")
    private Integer isActive;
    @TableField("calibrated_from")
    private Long calibratedFrom;
    @TableField("created_at")
    private LocalDateTime createdAt;
    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getBaselineId() { return baselineId; }
    public void setBaselineId(Long v) { this.baselineId = v; }
    public Long getStudentId() { return studentId; }
    public void setStudentId(Long v) { this.studentId = v; }
    public String getGoalType() { return goalType; }
    public void setGoalType(String v) { this.goalType = v; }
    public BigDecimal getTargetValue() { return targetValue; }
    public void setTargetValue(BigDecimal v) { this.targetValue = v; }
    public Integer getExpectedWeeks() { return expectedWeeks; }
    public void setExpectedWeeks(Integer v) { this.expectedWeeks = v; }
    public LocalDateTime getBaselineAt() { return baselineAt; }
    public void setBaselineAt(LocalDateTime v) { this.baselineAt = v; }
    public Integer getIsActive() { return isActive; }
    public void setIsActive(Integer v) { this.isActive = v; }
    public Long getCalibratedFrom() { return calibratedFrom; }
    public void setCalibratedFrom(Long v) { this.calibratedFrom = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime v) { this.updatedAt = v; }
}
