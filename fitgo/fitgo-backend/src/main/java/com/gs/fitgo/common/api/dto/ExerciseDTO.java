package com.gs.fitgo.common.api.dto;

import java.math.BigDecimal;

/** 动作字典（t_exercise）的请求与视图 DTO：教练编制计划时选动作带出默认参数，也可把自建动作存进字典。 */
public final class ExerciseDTO {

    private ExerciseDTO() {}

    /** 教练自建动作入字典：只需给名称/肌群，其余参数缺省用默认值。 */
    public static class Create {
        private String name;
        private String muscleGroup;
        private String equipment;
        private Integer sets;
        private Integer reps;
        private Integer intensityPct;
        private Integer restSec;
        private BigDecimal rpe;
        private String warmup;
        private String substitute;
        private String stopCondition;
        private String demoUrl;
        private String keyPoints;
        private String commonMistakes;

        public String getName() { return name; }
        public void setName(String v) { this.name = v; }
        public String getMuscleGroup() { return muscleGroup; }
        public void setMuscleGroup(String v) { this.muscleGroup = v; }
        public String getEquipment() { return equipment; }
        public void setEquipment(String v) { this.equipment = v; }
        public Integer getSets() { return sets; }
        public void setSets(Integer v) { this.sets = v; }
        public Integer getReps() { return reps; }
        public void setReps(Integer v) { this.reps = v; }
        public Integer getIntensityPct() { return intensityPct; }
        public void setIntensityPct(Integer v) { this.intensityPct = v; }
        public Integer getRestSec() { return restSec; }
        public void setRestSec(Integer v) { this.restSec = v; }
        public BigDecimal getRpe() { return rpe; }
        public void setRpe(BigDecimal v) { this.rpe = v; }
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
    }

    /** 字典条目：带默认组数/次数/强度/组间歇/RPE 与热身、替代、停止条件建议。 */
    public static class View {
        private Long exerciseId;
        private String name;
        private String muscleGroup;
        private String equipment;
        private Integer defaultSets;
        private Integer defaultReps;
        private Integer defaultIntensityPct;
        private Integer defaultRestSec;
        private BigDecimal defaultRpe;
        private String warmup;
        private String substitute;
        private String stopCondition;
        /** 动作示范链接（动图/短视频 URL）。 */
        private String demoUrl;
        /** 动作要点 / 教学提示。 */
        private String keyPoints;
        /** 常见错误。 */
        private String commonMistakes;
        /** BUILTIN 系统内置 / COACH 教练自建。 */
        private String source;
        /** 1 启用 / 0 停用；停用动作不下发教练编辑器，但历史计划仍可回显名称。 */
        private Integer enabled;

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
        public Integer getEnabled() { return enabled; }
        public void setEnabled(Integer v) { this.enabled = v; }
    }
}
