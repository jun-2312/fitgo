package com.gs.fitgo.common.api.dto;

import java.math.BigDecimal;

/** 学员身体数据记录：体重 / 体脂 / 围度，同一天只保留一条（按日期覆盖）。 */
public class BodyMetricDTO {
    private Long metricId;
    private String recordDate;
    private BigDecimal weightKg;
    private BigDecimal bodyFatPct;
    private BigDecimal waistCm;
    private BigDecimal chestCm;
    private BigDecimal hipCm;
    private BigDecimal armCm;
    private BigDecimal thighCm;
    private String note;

    public Long getMetricId() { return metricId; }
    public void setMetricId(Long v) { this.metricId = v; }
    public String getRecordDate() { return recordDate; }
    public void setRecordDate(String v) { this.recordDate = v; }
    public BigDecimal getWeightKg() { return weightKg; }
    public void setWeightKg(BigDecimal v) { this.weightKg = v; }
    public BigDecimal getBodyFatPct() { return bodyFatPct; }
    public void setBodyFatPct(BigDecimal v) { this.bodyFatPct = v; }
    public BigDecimal getWaistCm() { return waistCm; }
    public void setWaistCm(BigDecimal v) { this.waistCm = v; }
    public BigDecimal getChestCm() { return chestCm; }
    public void setChestCm(BigDecimal v) { this.chestCm = v; }
    public BigDecimal getHipCm() { return hipCm; }
    public void setHipCm(BigDecimal v) { this.hipCm = v; }
    public BigDecimal getArmCm() { return armCm; }
    public void setArmCm(BigDecimal v) { this.armCm = v; }
    public BigDecimal getThighCm() { return thighCm; }
    public void setThighCm(BigDecimal v) { this.thighCm = v; }
    public String getNote() { return note; }
    public void setNote(String v) { this.note = v; }
}
