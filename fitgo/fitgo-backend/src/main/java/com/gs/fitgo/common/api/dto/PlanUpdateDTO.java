package com.gs.fitgo.common.api.dto;

import java.util.List;
import java.util.Map;

/** 草稿原地编辑：覆盖该草稿的周历与动作明细（仅 DRAFT 可用）。 */
public class PlanUpdateDTO {

    public Integer totalWeeks;
    public String splitPattern;
    public String changeSummary;
    /** 开局日期 yyyy-MM-dd；不传沿用草稿原值。 */
    public String startDate;

    /** 按周安排；给了 weeks 就以 weeks 为准，未列出的周沿用最近一周。 */
    public List<PlanWeekDTO> weeks;
    /** 兼容旧前端：所有周共用的训练日与动作明细。 */
    public List<Integer> trainingDays;
    public List<Map<String, Object>> items;

    public Integer getTotalWeeks() { return totalWeeks; }
    public void setTotalWeeks(Integer totalWeeks) { this.totalWeeks = totalWeeks; }
    public String getSplitPattern() { return splitPattern; }
    public void setSplitPattern(String splitPattern) { this.splitPattern = splitPattern; }
    public String getChangeSummary() { return changeSummary; }
    public String getStartDate() { return startDate; }
    public void setStartDate(String v) { this.startDate = v; }
    public void setChangeSummary(String changeSummary) { this.changeSummary = changeSummary; }
    public List<PlanWeekDTO> getWeeks() { return weeks; }
    public void setWeeks(List<PlanWeekDTO> weeks) { this.weeks = weeks; }
    public List<Integer> getTrainingDays() { return trainingDays; }
    public void setTrainingDays(List<Integer> trainingDays) { this.trainingDays = trainingDays; }
    public List<Map<String, Object>> getItems() { return items; }
    public void setItems(List<Map<String, Object>> items) { this.items = items; }
}
