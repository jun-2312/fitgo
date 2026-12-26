package com.gs.fitgo.common.api.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** 共享契约 DTO（概要设计 5.2），字段与 frontend/src/types/dto.ts 逐项对应。 */
public class PlanVersionDTO {

    public Long planId;
    public Integer versionNo;
    public Integer totalWeeks;
    public String splitPattern;
    public Integer weeklyDays;
    /** 开局日期 yyyy-MM-dd。 */
    public String startDate;

    public String status;
    public String changeSummary;

    public Long getPlanId() { return planId; }
    public void setPlanId(Long planId) { this.planId = planId; }
    public Integer getVersionNo() { return versionNo; }
    public void setVersionNo(Integer versionNo) { this.versionNo = versionNo; }
    public Integer getTotalWeeks() { return totalWeeks; }
    public void setTotalWeeks(Integer totalWeeks) { this.totalWeeks = totalWeeks; }
    public String getSplitPattern() { return splitPattern; }
    public void setSplitPattern(String splitPattern) { this.splitPattern = splitPattern; }
    public Integer getWeeklyDays() { return weeklyDays; }
    public String getStartDate() { return startDate; }
    public void setStartDate(String v) { this.startDate = v; }
    public void setWeeklyDays(Integer weeklyDays) { this.weeklyDays = weeklyDays; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getChangeSummary() { return changeSummary; }
    public void setChangeSummary(String changeSummary) { this.changeSummary = changeSummary; }
}
