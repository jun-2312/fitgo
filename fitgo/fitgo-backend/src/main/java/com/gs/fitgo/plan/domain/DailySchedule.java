package com.gs.fitgo.plan.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** DT-08 按日展开的日课。 */
@TableName("t_daily_schedule")
public class DailySchedule {

    @TableId(value = "schedule_id", type = IdType.INPUT)
    private Long scheduleId;
    @TableField("plan_id")
    private Long planId;
    @TableField("train_date")
    private LocalDate trainDate;
    @TableField("week_no")
    private Integer weekNo;
    @TableField("day_no")
    private Integer dayNo;
    @TableField("reminder_at")
    private LocalTime reminderAt;
    @TableField("postpone_cnt")
    private Integer postponeCnt;
    @TableField("schedule_status")
    private String scheduleStatus;
    @TableField("created_at")
    private LocalDateTime createdAt;
    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getScheduleId() { return scheduleId; }
    public void setScheduleId(Long v) { this.scheduleId = v; }
    public Long getPlanId() { return planId; }
    public void setPlanId(Long v) { this.planId = v; }
    public LocalDate getTrainDate() { return trainDate; }
    public void setTrainDate(LocalDate v) { this.trainDate = v; }
    public Integer getWeekNo() { return weekNo; }
    public void setWeekNo(Integer v) { this.weekNo = v; }
    public Integer getDayNo() { return dayNo; }
    public void setDayNo(Integer v) { this.dayNo = v; }
    public LocalTime getReminderAt() { return reminderAt; }
    public void setReminderAt(LocalTime v) { this.reminderAt = v; }
    public Integer getPostponeCnt() { return postponeCnt; }
    public void setPostponeCnt(Integer v) { this.postponeCnt = v; }
    public String getScheduleStatus() { return scheduleStatus; }
    public void setScheduleStatus(String v) { this.scheduleStatus = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime v) { this.updatedAt = v; }
}
