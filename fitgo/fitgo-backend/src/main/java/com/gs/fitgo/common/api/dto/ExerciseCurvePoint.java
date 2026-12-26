package com.gs.fitgo.common.api.dto;

import java.math.BigDecimal;

/** 动作成绩进步曲线的数据点：某学员某天某个动作的最佳估算 1RM 组（1~10 次、RPE ≥ 6）。 */
public class ExerciseCurvePoint {

    public String statDate;
    public String exerciseName;
    public BigDecimal e1rmKg;
    public BigDecimal weightKg;
    public Integer reps;
    /** 进步指标类型：E1RM（负重估算 1RM，kg）/ REPS（自重动作最高有效次数，次）。 */
    public String metricType;
    /** 与 metricType 对应的统一指标值：E1RM 时为 e1rmKg，REPS 时为 reps。 */
    public BigDecimal metricValue;

    public String getStatDate() { return statDate; }
    public void setStatDate(String statDate) { this.statDate = statDate; }
    public String getExerciseName() { return exerciseName; }
    public void setExerciseName(String exerciseName) { this.exerciseName = exerciseName; }
    public BigDecimal getE1rmKg() { return e1rmKg; }
    public void setE1rmKg(BigDecimal e1rmKg) { this.e1rmKg = e1rmKg; }
    public BigDecimal getWeightKg() { return weightKg; }
    public void setWeightKg(BigDecimal weightKg) { this.weightKg = weightKg; }
    public Integer getReps() { return reps; }
    public void setReps(Integer reps) { this.reps = reps; }
    public String getMetricType() { return metricType; }
    public void setMetricType(String metricType) { this.metricType = metricType; }
    public BigDecimal getMetricValue() { return metricValue; }
    public void setMetricValue(BigDecimal metricValue) { this.metricValue = metricValue; }
}
