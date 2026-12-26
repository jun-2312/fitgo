package com.gs.fitgo.common.api.dto;

import java.util.List;
import java.util.Map;

/**
 * 某一周的训练安排：教练可以「一周一排」，也可以只排第 1 周再复制到后续周。
 * 未提供的周自动沿用上一周（周期化基线）。
 */
public class PlanWeekDTO {

    public Integer weekNo;
    /** 本周训练日，1=周一 … 7=周日；未给则由 items 的 dayNo 推导。 */
    public List<Integer> trainingDays;
    /** 本周动作明细，每项可带 dayNo；不带 dayNo 的动作应用到本周所有训练日。 */
    public List<Map<String, Object>> items;

    public Integer getWeekNo() { return weekNo; }
    public void setWeekNo(Integer weekNo) { this.weekNo = weekNo; }
    public List<Integer> getTrainingDays() { return trainingDays; }
    public void setTrainingDays(List<Integer> trainingDays) { this.trainingDays = trainingDays; }
    public List<Map<String, Object>> getItems() { return items; }
    public void setItems(List<Map<String, Object>> items) { this.items = items; }
}
