package com.gs.fitgo.common.api.dto;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** 共享契约 DTO（概要设计 5.2），字段与 frontend/src/types/dto.ts 逐项对应。 */
public class ReportView {

    public Long cycleId;
    public Long studentId;
    public Integer cycleNo;
    public BigDecimal executionRate;
    public BigDecimal volumeKg;
    public String levelTag;
    public String generatedAt;

    /** 观察窗：最近 N 个自然周（周一为界，含本周进行中）。 */
    public Integer weeks;
    public String windowStart;
    public String windowEnd;

    /** 出勤：应练天数来自日课，实练天数来自已完成会话。 */
    public Integer plannedDays;
    public Integer doneDays;
    /** 组数口径的执行率分母/分子，比按天更细。 */
    public Integer plannedSets;
    public Integer doneSets;

    /** 窗口内所有组的平均 RPE（RPE < 6 的热身组不计）。 */
    public BigDecimal avgRpe;
    /** 无法归属到肌群的组数（旧记录缺动作、或肌群字段为空），单列不参与判定。 */
    public Integer unmappedSets;

    /** 指标卡：数值 + 算法说明 + 读法说明。 */
    public List<MetricView> metrics = new ArrayList<>();
    /** 肌群周组数：报告的主图。 */
    public List<MuscleSetView> muscles = new ArrayList<>();
    /** 出勤日历格。 */
    public List<DayMark> days = new ArrayList<>();
    /** 自动生成的结论句（只陈述能judged的事）。 */
    public List<String> highlights = new ArrayList<>();
    /** 口径与证据边界声明。 */
    public String disclaimer;

    /** 学员展示名，教练端查看报告时用 */
    public String studentName;
    /** 参考区间的推导依据（按画像个性化，不再是全员同一把尺子）。 */
    public String ruleBasis;
    /** 窗口样本是否足以下判定；false 时不下低于/高于的结论。 */
    public Boolean dataSufficient;
    /** 不下判定的原因（样本不足、未排课等），可为空。 */
    public String withheldNote;

    /** 教练最新一条批注；未批注时为 null。 */
    public ReportFeedbackView coachNote;
    /** 学员主观反馈，按时间升序，最多 5 条。 */
    public List<ReportFeedbackView> selfReports = new ArrayList<>();

    public String getStudentName() { return studentName; }
    public void setStudentName(String v) { this.studentName = v; }
    public String getRuleBasis() { return ruleBasis; }
    public void setRuleBasis(String v) { this.ruleBasis = v; }
    public Boolean getDataSufficient() { return dataSufficient; }
    public void setDataSufficient(Boolean v) { this.dataSufficient = v; }
    public String getWithheldNote() { return withheldNote; }
    public void setWithheldNote(String v) { this.withheldNote = v; }
    public ReportFeedbackView getCoachNote() { return coachNote; }
    public void setCoachNote(ReportFeedbackView v) { this.coachNote = v; }
    public List<ReportFeedbackView> getSelfReports() { return selfReports; }
    public void setSelfReports(List<ReportFeedbackView> v) { this.selfReports = v; }

    public Long getCycleId() { return cycleId; }
    public void setCycleId(Long cycleId) { this.cycleId = cycleId; }
    public Long getStudentId() { return studentId; }
    public void setStudentId(Long studentId) { this.studentId = studentId; }
    public Integer getCycleNo() { return cycleNo; }
    public void setCycleNo(Integer cycleNo) { this.cycleNo = cycleNo; }
    public BigDecimal getExecutionRate() { return executionRate; }
    public void setExecutionRate(BigDecimal executionRate) { this.executionRate = executionRate; }
    public BigDecimal getVolumeKg() { return volumeKg; }
    public void setVolumeKg(BigDecimal volumeKg) { this.volumeKg = volumeKg; }
    public String getLevelTag() { return levelTag; }
    public void setLevelTag(String levelTag) { this.levelTag = levelTag; }
    public String getGeneratedAt() { return generatedAt; }
    public void setGeneratedAt(String generatedAt) { this.generatedAt = generatedAt; }
    public Integer getWeeks() { return weeks; }
    public void setWeeks(Integer weeks) { this.weeks = weeks; }
    public String getWindowStart() { return windowStart; }
    public void setWindowStart(String windowStart) { this.windowStart = windowStart; }
    public String getWindowEnd() { return windowEnd; }
    public void setWindowEnd(String windowEnd) { this.windowEnd = windowEnd; }
    public Integer getPlannedDays() { return plannedDays; }
    public void setPlannedDays(Integer plannedDays) { this.plannedDays = plannedDays; }
    public Integer getDoneDays() { return doneDays; }
    public void setDoneDays(Integer doneDays) { this.doneDays = doneDays; }
    public Integer getPlannedSets() { return plannedSets; }
    public void setPlannedSets(Integer plannedSets) { this.plannedSets = plannedSets; }
    public Integer getDoneSets() { return doneSets; }
    public void setDoneSets(Integer doneSets) { this.doneSets = doneSets; }
    public BigDecimal getAvgRpe() { return avgRpe; }
    public void setAvgRpe(BigDecimal avgRpe) { this.avgRpe = avgRpe; }
    public Integer getUnmappedSets() { return unmappedSets; }
    public void setUnmappedSets(Integer unmappedSets) { this.unmappedSets = unmappedSets; }
    public List<MetricView> getMetrics() { return metrics; }
    public void setMetrics(List<MetricView> metrics) { this.metrics = metrics; }
    public List<MuscleSetView> getMuscles() { return muscles; }
    public void setMuscles(List<MuscleSetView> muscles) { this.muscles = muscles; }
    public List<DayMark> getDays() { return days; }
    public void setDays(List<DayMark> days) { this.days = days; }
    public List<String> getHighlights() { return highlights; }
    public void setHighlights(List<String> highlights) { this.highlights = highlights; }
    public String getDisclaimer() { return disclaimer; }
    public void setDisclaimer(String disclaimer) { this.disclaimer = disclaimer; }

    /** 本期教练复盘结论（按关系 + 周期号存档；未提交时为空）。 */
    public String conclusion;
    public String getConclusion() { return conclusion; }
    public void setConclusion(String v) { this.conclusion = v; }
}
