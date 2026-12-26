package com.gs.fitgo.plan.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** DT-09 计划动作明细；健康禁忌仅提示，不构成诊断结论。 */
@TableName("t_plan_exercise")
public class PlanExercise {

    @TableId(value = "item_id", type = IdType.INPUT)
    private Long itemId;
    @TableField("schedule_id")
    private Long scheduleId;
    @TableField("exercise_name")
    private String exerciseName;
    @TableField("muscle_group")
    private String muscleGroup;
    @TableField("sets")
    private Integer sets;
    @TableField("reps")
    private Integer reps;
    @TableField("intensity_pct")
    private Integer intensityPct;
    @TableField("rest_sec")
    private Integer restSec;
    @TableField("warmup")
    private String warmup;
    @TableField("substitute")
    private String substitute;
    @TableField("stop_condition")
    private String stopCondition;
    @TableField("expected_duration_sec")
    private Integer expectedDurationSec;
    @TableField("rpe_target")
    private BigDecimal rpeTarget;
    @TableField("contraindication_flag")
    private Integer contraindicationFlag;
    @TableField("created_at")
    private LocalDateTime createdAt;
    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getItemId() { return itemId; }
    public void setItemId(Long v) { this.itemId = v; }
    public Long getScheduleId() { return scheduleId; }
    public void setScheduleId(Long v) { this.scheduleId = v; }
    public String getExerciseName() { return exerciseName; }
    public void setExerciseName(String v) { this.exerciseName = v; }
    public String getMuscleGroup() { return muscleGroup; }
    public void setMuscleGroup(String v) { this.muscleGroup = v; }
    public Integer getSets() { return sets; }
    public void setSets(Integer v) { this.sets = v; }
    public Integer getReps() { return reps; }
    public void setReps(Integer v) { this.reps = v; }
    public Integer getIntensityPct() { return intensityPct; }
    public void setIntensityPct(Integer v) { this.intensityPct = v; }
    public Integer getRestSec() { return restSec; }
    public void setRestSec(Integer v) { this.restSec = v; }
    public String getWarmup() { return warmup; }
    public void setWarmup(String v) { this.warmup = v; }
    public String getSubstitute() { return substitute; }
    public void setSubstitute(String v) { this.substitute = v; }
    public String getStopCondition() { return stopCondition; }
    public void setStopCondition(String v) { this.stopCondition = v; }
    public Integer getExpectedDurationSec() { return expectedDurationSec; }
    public void setExpectedDurationSec(Integer v) { this.expectedDurationSec = v; }
    public BigDecimal getRpeTarget() { return rpeTarget; }
    public void setRpeTarget(BigDecimal v) { this.rpeTarget = v; }
    public Integer getContraindicationFlag() { return contraindicationFlag; }
    public void setContraindicationFlag(Integer v) { this.contraindicationFlag = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime v) { this.updatedAt = v; }
}
