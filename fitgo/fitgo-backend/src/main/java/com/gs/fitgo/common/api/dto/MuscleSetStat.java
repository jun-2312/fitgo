package com.gs.fitgo.common.api.dto;

import java.math.BigDecimal;

/**
 * M-05 → M-07 内部结构：某肌群在观察窗内的组次汇总。
 * muscle 保留原始库值（可能是脏值），归一化由 M-07 负责，避免写入侧改口径。
 */
public class MuscleSetStat {

    public String muscle;
    public Integer setsDone;
    public BigDecimal volumeKg;
    public BigDecimal avgRpe;
    public Integer trainDays;

    public String getMuscle() { return muscle; }
    public void setMuscle(String muscle) { this.muscle = muscle; }
    public Integer getSetsDone() { return setsDone; }
    public void setSetsDone(Integer setsDone) { this.setsDone = setsDone; }
    public BigDecimal getVolumeKg() { return volumeKg; }
    public void setVolumeKg(BigDecimal volumeKg) { this.volumeKg = volumeKg; }
    public BigDecimal getAvgRpe() { return avgRpe; }
    public void setAvgRpe(BigDecimal avgRpe) { this.avgRpe = avgRpe; }
    public Integer getTrainDays() { return trainDays; }
    public void setTrainDays(Integer trainDays) { this.trainDays = trainDays; }
}
