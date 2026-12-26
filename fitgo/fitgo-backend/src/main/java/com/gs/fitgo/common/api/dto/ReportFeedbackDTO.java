package com.gs.fitgo.common.api.dto;

/**
 * 阶段报告批注／反馈入参。
 * 教练只用 content；学员可填疲劳、酸痛、睡眠、疼痛部位与文字。
 */
public class ReportFeedbackDTO {

    public Integer fatigue;
    public Integer soreness;
    public Double sleepHours;
    public String painParts;
    public String content;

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
}
