package com.gs.fitgo.common.api.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** 共享契约 DTO（概要设计 5.2），字段与 frontend/src/types/dto.ts 逐项对应。 */
public class SummaryView {

    public String statDate;
    public Integer plannedSets;
    public Integer doneSets;
    public BigDecimal executionRate;
    public BigDecimal volumeKg;
    public Integer streakDays;

    public String getStatDate() { return statDate; }
    public void setStatDate(String statDate) { this.statDate = statDate; }
    public Integer getPlannedSets() { return plannedSets; }
    public void setPlannedSets(Integer plannedSets) { this.plannedSets = plannedSets; }
    public Integer getDoneSets() { return doneSets; }
    public void setDoneSets(Integer doneSets) { this.doneSets = doneSets; }
    public BigDecimal getExecutionRate() { return executionRate; }
    public void setExecutionRate(BigDecimal executionRate) { this.executionRate = executionRate; }
    public BigDecimal getVolumeKg() { return volumeKg; }
    public void setVolumeKg(BigDecimal volumeKg) { this.volumeKg = volumeKg; }
    public Integer getStreakDays() { return streakDays; }
    public void setStreakDays(Integer streakDays) { this.streakDays = streakDays; }
}
