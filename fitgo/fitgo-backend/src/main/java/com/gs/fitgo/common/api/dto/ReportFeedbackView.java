package com.gs.fitgo.common.api.dto;

/** 阶段报告里的一条批注或主观反馈（t_report_feedback）。 */
public class ReportFeedbackView {

    public Long feedbackId;
    /** COACH 教练批注 / STUDENT 学员主观反馈 */
    public String authorRole;
    public Integer fatigue;
    public Integer soreness;
    public Double sleepHours;
    public String painParts;
    public String content;
    public String createdAt;

    public Long getFeedbackId() { return feedbackId; }
    public void setFeedbackId(Long v) { this.feedbackId = v; }
    public String getAuthorRole() { return authorRole; }
    public void setAuthorRole(String v) { this.authorRole = v; }
    public Integer getFatigue() { return fatigue; }
    public void setFatigue(Integer v) { this.fatigue = v; }
    public Integer getSoreness() { return soreness; }
    public void setSoreness(Integer v) { this.soreness = v; }
    public Double getSleepHours() { return sleepHours; }
    public void setSleepHours(Double v) { this.sleepHours = v; }
    public String getPainParts() { return painParts; }
    public void setPainParts(String v) { this.painParts = v; }
    public String getContent() { return content; }
    public void setContent(String v) { this.content = v; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String v) { this.createdAt = v; }
}
