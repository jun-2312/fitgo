package com.gs.fitgo.common.api.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** 共享契约 DTO（概要设计 5.2），字段与 frontend/src/types/dto.ts 逐项对应。 */
public class DashboardView {

    public Long studentId;
    public BigDecimal executionRate;
    /** 最近一次打卡日无派发计划（自由训练/补交）时为 true，执行率不适用。 */
    public Boolean freeTraining;
    public BigDecimal volumeKg;
    public Integer streakDays;
    public java.util.List<SummaryView> last7Days;

    public Long getStudentId() { return studentId; }
    public void setStudentId(Long studentId) { this.studentId = studentId; }
    public BigDecimal getExecutionRate() { return executionRate; }
    public void setExecutionRate(BigDecimal executionRate) { this.executionRate = executionRate; }
    public Boolean getFreeTraining() { return freeTraining; }
    public void setFreeTraining(Boolean freeTraining) { this.freeTraining = freeTraining; }
    public BigDecimal getVolumeKg() { return volumeKg; }
    public void setVolumeKg(BigDecimal volumeKg) { this.volumeKg = volumeKg; }
    public Integer getStreakDays() { return streakDays; }
    public void setStreakDays(Integer streakDays) { this.streakDays = streakDays; }
    public java.util.List<SummaryView> getLast7Days() { return last7Days; }
    public void setLast7Days(java.util.List<SummaryView> last7Days) { this.last7Days = last7Days; }
}
