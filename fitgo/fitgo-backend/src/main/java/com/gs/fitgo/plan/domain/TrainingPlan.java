package com.gs.fitgo.plan.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** DT-07 训练计划与不可变版本快照；教练主导，已派发只读，调整生成新版本。 */
@TableName("t_training_plan")
public class TrainingPlan {

    @TableId(value = "plan_id", type = IdType.INPUT)
    private Long planId;
    @TableField("relation_id")
    private Long relationId;
    @TableField("version_no")
    private Integer versionNo;
    @TableField("total_weeks")
    private Integer totalWeeks;
    @TableField("split_pattern")
    private String splitPattern;
    @TableField("weekly_days")
    private Integer weeklyDays;
    /** 第 1 周训练周的「开局日期」：该日期之前的星期几在第 1 周不可排课。 */
    @TableField("start_date")
    private java.time.LocalDate startDate;
    @TableField("status")
    private String status;
    @TableField("change_summary")
    private String changeSummary;
    @TableField("received_at")
    private LocalDateTime receivedAt;
    @TableField("created_by")
    private Long createdBy;
    @TableField("created_at")
    private LocalDateTime createdAt;
    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getPlanId() { return planId; }
    public void setPlanId(Long v) { this.planId = v; }
    public Long getRelationId() { return relationId; }
    public void setRelationId(Long v) { this.relationId = v; }
    public Integer getVersionNo() { return versionNo; }
    public void setVersionNo(Integer v) { this.versionNo = v; }
    public Integer getTotalWeeks() { return totalWeeks; }
    public void setTotalWeeks(Integer v) { this.totalWeeks = v; }
    public String getSplitPattern() { return splitPattern; }
    public void setSplitPattern(String v) { this.splitPattern = v; }
    public Integer getWeeklyDays() { return weeklyDays; }
    public void setWeeklyDays(Integer v) { this.weeklyDays = v; }
    public java.time.LocalDate getStartDate() { return startDate; }
    public void setStartDate(java.time.LocalDate v) { this.startDate = v; }
    public String getStatus() { return status; }
    public void setStatus(String v) { this.status = v; }
    public String getChangeSummary() { return changeSummary; }
    public void setChangeSummary(String v) { this.changeSummary = v; }
    public LocalDateTime getReceivedAt() { return receivedAt; }
    public void setReceivedAt(LocalDateTime v) { this.receivedAt = v; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long v) { this.createdBy = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime v) { this.updatedAt = v; }
}
