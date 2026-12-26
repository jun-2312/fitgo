package com.gs.fitgo.common.api.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** 共享契约 DTO（概要设计 5.2），字段与 frontend/src/types/dto.ts 逐项对应。 */
public class ScheduleView {

    public Long scheduleId;
    public Long planId;
    public String trainDate;
    public Integer weekNo;
    public Integer dayNo;
    public String scheduleStatus;
    public Integer postponeCnt;
    public String reminderAt;

    public Long getScheduleId() { return scheduleId; }
    public void setScheduleId(Long scheduleId) { this.scheduleId = scheduleId; }
    public Long getPlanId() { return planId; }
    public void setPlanId(Long planId) { this.planId = planId; }
    public String getTrainDate() { return trainDate; }
    public void setTrainDate(String trainDate) { this.trainDate = trainDate; }
    public Integer getWeekNo() { return weekNo; }
    public void setWeekNo(Integer weekNo) { this.weekNo = weekNo; }
    public Integer getDayNo() { return dayNo; }
    public void setDayNo(Integer dayNo) { this.dayNo = dayNo; }
    public String getScheduleStatus() { return scheduleStatus; }
    public void setScheduleStatus(String scheduleStatus) { this.scheduleStatus = scheduleStatus; }
    public Integer getPostponeCnt() { return postponeCnt; }
    public void setPostponeCnt(Integer postponeCnt) { this.postponeCnt = postponeCnt; }
    public String getReminderAt() { return reminderAt; }
    public void setReminderAt(String reminderAt) { this.reminderAt = reminderAt; }
}
