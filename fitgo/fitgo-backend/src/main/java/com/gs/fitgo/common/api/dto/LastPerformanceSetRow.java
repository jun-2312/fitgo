package com.gs.fitgo.common.api.dto;

import java.math.BigDecimal;

/** Mapper 行：最近一次同动作的逐组记录（由 CheckinQueryServiceImpl 组装为 LastPerformanceView）。 */
public class LastPerformanceSetRow {

    public String exerciseName;
    public String statDate;
    public Integer setNo;
    public BigDecimal weightKg;
    public Integer reps;

    public String getExerciseName() { return exerciseName; }
    public void setExerciseName(String exerciseName) { this.exerciseName = exerciseName; }
    public String getStatDate() { return statDate; }
    public void setStatDate(String statDate) { this.statDate = statDate; }
    public Integer getSetNo() { return setNo; }
    public void setSetNo(Integer setNo) { this.setNo = setNo; }
    public BigDecimal getWeightKg() { return weightKg; }
    public void setWeightKg(BigDecimal weightKg) { this.weightKg = weightKg; }
    public Integer getReps() { return reps; }
    public void setReps(Integer reps) { this.reps = reps; }
}
