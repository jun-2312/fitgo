package com.gs.fitgo.common.api.dto;

import java.math.BigDecimal;

/**
 * 阶段报告的单个肌群条目（API-26）。
 * 口径：一条 t_set_record = 1 组有效组；RPE < 6 视为热身不计入。
 * 参考区间为群体平均区间，不构成达标结论，最终由教练判断。
 */
public class MuscleSetView {

    public String muscle;
    /** 窗口内实际计入的有效组数。 */
    public Integer setsDone;
    /** 窗口内计划组数（同窗口日课目标组之和）。 */
    public Integer setsPlanned;
    /** 周均有效组 = setsDone / 窗口周数。 */
    public BigDecimal weeklySets;
    public BigDecimal weeklyPlanned;
    public BigDecimal volumeKg;
    public BigDecimal avgRpe;
    /** 该肌群出现在几个训练日。 */
    public Integer trainDays;
    /** 参考区间下限/上限（组/周）。 */
    public Integer minSets;
    public Integer maxSets;
    /** BELOW / IN_RANGE / ABOVE / NOT_STARTED / NO_PLAN / INSUFFICIENT */
    public String verdict;
    /** 面向学员的一句话判定。 */
    public String verdictText;
    /** 这一项怎么算、怎么读。 */
    public String explain;
    /** 该肌群参考区间的推导依据（按画像个性化）。 */
    public String rangeBasis;

    public String getMuscle() { return muscle; }
    public void setMuscle(String muscle) { this.muscle = muscle; }
    public Integer getSetsDone() { return setsDone; }
    public void setSetsDone(Integer setsDone) { this.setsDone = setsDone; }
    public Integer getSetsPlanned() { return setsPlanned; }
    public void setSetsPlanned(Integer setsPlanned) { this.setsPlanned = setsPlanned; }
    public BigDecimal getWeeklySets() { return weeklySets; }
    public void setWeeklySets(BigDecimal weeklySets) { this.weeklySets = weeklySets; }
    public BigDecimal getWeeklyPlanned() { return weeklyPlanned; }
    public void setWeeklyPlanned(BigDecimal weeklyPlanned) { this.weeklyPlanned = weeklyPlanned; }
    public BigDecimal getVolumeKg() { return volumeKg; }
    public void setVolumeKg(BigDecimal volumeKg) { this.volumeKg = volumeKg; }
    public BigDecimal getAvgRpe() { return avgRpe; }
    public void setAvgRpe(BigDecimal avgRpe) { this.avgRpe = avgRpe; }
    public Integer getTrainDays() { return trainDays; }
    public void setTrainDays(Integer trainDays) { this.trainDays = trainDays; }
    public Integer getMinSets() { return minSets; }
    public void setMinSets(Integer minSets) { this.minSets = minSets; }
    public Integer getMaxSets() { return maxSets; }
    public void setMaxSets(Integer maxSets) { this.maxSets = maxSets; }
    public String getVerdict() { return verdict; }
    public void setVerdict(String verdict) { this.verdict = verdict; }
    public String getVerdictText() { return verdictText; }
    public void setVerdictText(String verdictText) { this.verdictText = verdictText; }
    public String getExplain() { return explain; }
    public void setExplain(String explain) { this.explain = explain; }
    public String getRangeBasis() { return rangeBasis; }
    public void setRangeBasis(String v) { this.rangeBasis = v; }
}
