package com.gs.fitgo.common.api.dto;

import java.math.BigDecimal;

/** 动作进步曲线的数据点：某学员某天某个动作的最大重量、总容量、组数与最高次数。 */
public class ExerciseProgressPoint {

    public String statDate;
    public String exerciseName;
    public BigDecimal maxWeightKg;
    public BigDecimal volumeKg;
    public Integer setsDone;
    public Integer topReps;

    public String getStatDate() { return statDate; }
    public void setStatDate(String statDate) { this.statDate = statDate; }
    public String getExerciseName() { return exerciseName; }
    public void setExerciseName(String exerciseName) { this.exerciseName = exerciseName; }
    public BigDecimal getMaxWeightKg() { return maxWeightKg; }
    public void setMaxWeightKg(BigDecimal maxWeightKg) { this.maxWeightKg = maxWeightKg; }
    public BigDecimal getVolumeKg() { return volumeKg; }
    public void setVolumeKg(BigDecimal volumeKg) { this.volumeKg = volumeKg; }
    public Integer getSetsDone() { return setsDone; }
    public void setSetsDone(Integer setsDone) { this.setsDone = setsDone; }
    public Integer getTopReps() { return topReps; }
    public void setTopReps(Integer topReps) { this.topReps = topReps; }
}
