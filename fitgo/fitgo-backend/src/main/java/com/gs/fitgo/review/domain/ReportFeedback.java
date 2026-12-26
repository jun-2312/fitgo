package com.gs.fitgo.review.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** DT-15 阶段报告批注与主观反馈；一条报告可多条，展示取最新。 */
@TableName("t_report_feedback")
public class ReportFeedback {

    @TableId(value = "feedback_id", type = IdType.INPUT)
    private Long feedbackId;
    @TableField("relation_id")
    private Long relationId;
    @TableField("cycle_id")
    private Long cycleId;
    @TableField("author_role")
    private String authorRole;
    @TableField("author_id")
    private Long authorId;
    @TableField("fatigue")
    private Integer fatigue;
    @TableField("soreness")
    private Integer soreness;
    @TableField("sleep_hours")
    private BigDecimal sleepHours;
    @TableField("pain_parts")
    private String painParts;
    @TableField("content")
    private String content;
    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getFeedbackId() { return feedbackId; }
    public void setFeedbackId(Long v) { this.feedbackId = v; }
    public Long getRelationId() { return relationId; }
    public void setRelationId(Long v) { this.relationId = v; }
    public Long getCycleId() { return cycleId; }
    public void setCycleId(Long v) { this.cycleId = v; }
    public String getAuthorRole() { return authorRole; }
    public void setAuthorRole(String v) { this.authorRole = v; }
    public Long getAuthorId() { return authorId; }
    public void setAuthorId(Long v) { this.authorId = v; }
    public Integer getFatigue() { return fatigue; }
    public void setFatigue(Integer v) { this.fatigue = v; }
    public Integer getSoreness() { return soreness; }
    public void setSoreness(Integer v) { this.soreness = v; }
    public BigDecimal getSleepHours() { return sleepHours; }
    public void setSleepHours(BigDecimal v) { this.sleepHours = v; }
    public String getPainParts() { return painParts; }
    public void setPainParts(String v) { this.painParts = v; }
    public String getContent() { return content; }
    public void setContent(String v) { this.content = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
}
