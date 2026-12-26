package com.gs.fitgo.common.api.dto;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * M-04 → M-07 内部结构：某关系当前生效计划在观察窗内的计划量。
 * 只读快照，用于给「实练组数」提供分母；不参与计划编制。
 */
public class PlanWindowStat {

    /** 窗口内有日课的天数（应练天数）。 */
    public Integer plannedDays;
    /** 窗口内计划总组数。 */
    public Integer plannedSets;
    /** 原始肌群 → 计划组数（脏值原样返回，由 M-07 归一化）。 */
    public Map<String, Integer> muscleSets = new LinkedHashMap<>();
    /** yyyy-MM-dd → 计划组数。 */
    public Map<String, Integer> dailySets = new LinkedHashMap<>();

    public Integer getPlannedDays() { return plannedDays; }
    public void setPlannedDays(Integer plannedDays) { this.plannedDays = plannedDays; }
    public Integer getPlannedSets() { return plannedSets; }
    public void setPlannedSets(Integer plannedSets) { this.plannedSets = plannedSets; }
    public Map<String, Integer> getMuscleSets() { return muscleSets; }
    public void setMuscleSets(Map<String, Integer> muscleSets) { this.muscleSets = muscleSets; }
    public Map<String, Integer> getDailySets() { return dailySets; }
    public void setDailySets(Map<String, Integer> dailySets) { this.dailySets = dailySets; }
}
