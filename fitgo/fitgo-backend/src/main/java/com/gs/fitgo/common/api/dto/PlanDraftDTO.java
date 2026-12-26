package com.gs.fitgo.common.api.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** 共享契约 DTO（概要设计 5.2），字段与 frontend/src/types/dto.ts 逐项对应。 */
public class PlanDraftDTO {

    public Long relationId;
    public Integer totalWeeks;
    public String splitPattern;
    public Integer weeklyDays;
    /** 训练日集合，1=周一 … 7=周日；未提供时按 weeklyDays 从周一顺排。 */
    public java.util.List<Integer> trainingDays;
    /** 动作明细，可带 dayNo（1-7）；不带 dayNo 的动作应用到所有训练日。 */
    public java.util.List<java.util.Map<String,Object>> items;
    /** 按周安排；给了 weeks 就以 weeks 为准，未列出的周沿用最近一周。 */
    public java.util.List<PlanWeekDTO> weeks;
    public String changeSummary;
    /** 开局日期 yyyy-MM-dd；不传默认今天，该日期之前的星期几在第 1 周不可排课。 */
    public String startDate;


    public Long getRelationId() { return relationId; }
    public void setRelationId(Long relationId) { this.relationId = relationId; }
    public Integer getTotalWeeks() { return totalWeeks; }
    public void setTotalWeeks(Integer totalWeeks) { this.totalWeeks = totalWeeks; }
    public String getSplitPattern() { return splitPattern; }
    public void setSplitPattern(String splitPattern) { this.splitPattern = splitPattern; }
    public Integer getWeeklyDays() { return weeklyDays; }
    public void setWeeklyDays(Integer weeklyDays) { this.weeklyDays = weeklyDays; }
    public java.util.List<Integer> getTrainingDays() { return trainingDays; }
    public void setTrainingDays(java.util.List<Integer> trainingDays) { this.trainingDays = trainingDays; }
    public java.util.List<java.util.Map<String,Object>> getItems() { return items; }
    public void setItems(java.util.List<java.util.Map<String,Object>> items) { this.items = items; }
    public java.util.List<PlanWeekDTO> getWeeks() { return weeks; }
    public void setWeeks(java.util.List<PlanWeekDTO> weeks) { this.weeks = weeks; }
    public String getChangeSummary() { return changeSummary; }
    public String getStartDate() { return startDate; }
    public void setStartDate(String v) { this.startDate = v; }
    public void setChangeSummary(String changeSummary) { this.changeSummary = changeSummary; }
}
