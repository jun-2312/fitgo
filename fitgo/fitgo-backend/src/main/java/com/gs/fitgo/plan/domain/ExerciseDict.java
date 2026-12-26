package com.gs.fitgo.plan.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 动作字典（附属表 t_exercise）：把原来 DictService 里的 12 个名称常量升级成带默认参数的可维护字典。
 * 一行 = 一个动作 + 一组可复用的默认训练参数；编制计划选动作时直接带出，改完只作用于当天日课。
 * muscle_group 固定用报表口径 6 大肌群（胸/背/腿/肩/臂/核心），保证按动作统计与按肌群统计同一套归属。
 */
@TableName("t_exercise")
public class ExerciseDict {

    @TableId(value = "exercise_id", type = IdType.INPUT)
    private Long exerciseId;
    @TableField("name")
    private String name;
    @TableField("muscle_group")
    private String muscleGroup;
    @TableField("equipment")
    private String equipment;
    @TableField("default_sets")
    private Integer defaultSets;
    @TableField("default_reps")
    private Integer defaultReps;
    @TableField("default_intensity_pct")
    private Integer defaultIntensityPct;
    @TableField("default_rest_sec")
    private Integer defaultRestSec;
    @TableField("default_rpe")
    private BigDecimal defaultRpe;
    @TableField("warmup")
    private String warmup;
    @TableField("substitute")
    private String substitute;
    @TableField("stop_condition")
    private String stopCondition;
    @TableField("demo_url")
    private String demoUrl;
    @TableField("key_points")
    private String keyPoints;
    @TableField("common_mistakes")
    private String commonMistakes;
    @TableField("source")
    private String source;
    @TableField("owner_coach_id")
    private Long ownerCoachId;
    @TableField("enabled")
    private Integer enabled;
    @TableField("created_at")
    private LocalDateTime createdAt;
    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getExerciseId() { return exerciseId; }
    public void setExerciseId(Long v) { this.exerciseId = v; }
    public String getName() { return name; }
    public void setName(String v) { this.name = v; }
    public String getMuscleGroup() { return muscleGroup; }
    public void setMuscleGroup(String v) { this.muscleGroup = v; }
    public String getEquipment() { return equipment; }
    public void setEquipment(String v) { this.equipment = v; }
    public Integer getDefaultSets() { return defaultSets; }
    public void setDefaultSets(Integer v) { this.defaultSets = v; }
    public Integer getDefaultReps() { return defaultReps; }
    public void setDefaultReps(Integer v) { this.defaultReps = v; }
    public Integer getDefaultIntensityPct() { return defaultIntensityPct; }
    public void setDefaultIntensityPct(Integer v) { this.defaultIntensityPct = v; }
    public Integer getDefaultRestSec() { return defaultRestSec; }
    public void setDefaultRestSec(Integer v) { this.defaultRestSec = v; }
    public BigDecimal getDefaultRpe() { return defaultRpe; }
    public void setDefaultRpe(BigDecimal v) { this.defaultRpe = v; }
    public String getWarmup() { return warmup; }
    public void setWarmup(String v) { this.warmup = v; }
    public String getSubstitute() { return substitute; }
    public void setSubstitute(String v) { this.substitute = v; }
    public String getStopCondition() { return stopCondition; }
    public void setStopCondition(String v) { this.stopCondition = v; }
    public String getDemoUrl() { return demoUrl; }
    public void setDemoUrl(String v) { this.demoUrl = v; }
    public String getKeyPoints() { return keyPoints; }
    public void setKeyPoints(String v) { this.keyPoints = v; }
    public String getCommonMistakes() { return commonMistakes; }
    public void setCommonMistakes(String v) { this.commonMistakes = v; }
    public String getSource() { return source; }
    public void setSource(String v) { this.source = v; }
    public Long getOwnerCoachId() { return ownerCoachId; }
    public void setOwnerCoachId(Long v) { this.ownerCoachId = v; }
    public Integer getEnabled() { return enabled; }
    public void setEnabled(Integer v) { this.enabled = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime v) { this.updatedAt = v; }
}
