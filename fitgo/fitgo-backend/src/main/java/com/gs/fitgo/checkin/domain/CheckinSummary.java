package com.gs.fitgo.checkin.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** DT-12 打卡汇总快照（只读快照，教练端与报表消费）。 */
@TableName("t_checkin_summary")
public class CheckinSummary {

    @TableId(value = "summary_id", type = IdType.INPUT)
    private Long summaryId;
    @TableField("student_id")
    private Long studentId;
    @TableField("stat_date")
    private LocalDate statDate;
    @TableField("planned_sets")
    private Integer plannedSets;
    @TableField("done_sets")
    private Integer doneSets;
    @TableField("execution_rate")
    private BigDecimal executionRate;
    @TableField("volume_kg")
    private BigDecimal volumeKg;
    @TableField("streak_days")
    private Integer streakDays;
    @TableField("synced_to_coach_at")
    private LocalDateTime syncedToCoachAt;
    @TableField("created_at")
    private LocalDateTime createdAt;
    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getSummaryId() { return summaryId; }
    public void setSummaryId(Long v) { this.summaryId = v; }
    public Long getStudentId() { return studentId; }
    public void setStudentId(Long v) { this.studentId = v; }
    public LocalDate getStatDate() { return statDate; }
    public void setStatDate(LocalDate v) { this.statDate = v; }
    public Integer getPlannedSets() { return plannedSets; }
    public void setPlannedSets(Integer v) { this.plannedSets = v; }
    public Integer getDoneSets() { return doneSets; }
    public void setDoneSets(Integer v) { this.doneSets = v; }
    public BigDecimal getExecutionRate() { return executionRate; }
    public void setExecutionRate(BigDecimal v) { this.executionRate = v; }
    public BigDecimal getVolumeKg() { return volumeKg; }
    public void setVolumeKg(BigDecimal v) { this.volumeKg = v; }
    public Integer getStreakDays() { return streakDays; }
    public void setStreakDays(Integer v) { this.streakDays = v; }
    public LocalDateTime getSyncedToCoachAt() { return syncedToCoachAt; }
    public void setSyncedToCoachAt(LocalDateTime v) { this.syncedToCoachAt = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime v) { this.updatedAt = v; }
}
