package com.gs.fitgo.feedback.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/** 训练后反馈（t_training_feedback）：学员上报疲劳/酸痛/疼痛，进入教练待处理闭环。 */
@TableName("t_training_feedback")
public class TrainingFeedback {
    @TableId(value = "feedback_id", type = IdType.INPUT)
    private Long feedbackId;
    @TableField("relation_id")
    private Long relationId;
    @TableField("student_id")
    private Long studentId;
    @TableField("session_id")
    private Long sessionId;
    @TableField("fatigue")
    private Integer fatigue;
    @TableField("soreness")
    private Integer soreness;
    @TableField("pain_parts")
    private String painParts;
    @TableField("exercise_name")
    private String exerciseName;
    @TableField("note")
    private String note;
    @TableField("status")
    private String status;
    @TableField("reply")
    private String reply;
    @TableField("handled_at")
    private LocalDateTime handledAt;
    @TableField("created_at")
    private LocalDateTime createdAt;
    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getFeedbackId() { return feedbackId; }
    public void setFeedbackId(Long v) { this.feedbackId = v; }
    public Long getRelationId() { return relationId; }
    public void setRelationId(Long v) { this.relationId = v; }
    public Long getStudentId() { return studentId; }
    public void setStudentId(Long v) { this.studentId = v; }
    public Long getSessionId() { return sessionId; }
    public void setSessionId(Long v) { this.sessionId = v; }
    public Integer getFatigue() { return fatigue; }
    public void setFatigue(Integer v) { this.fatigue = v; }
    public Integer getSoreness() { return soreness; }
    public void setSoreness(Integer v) { this.soreness = v; }
    public String getPainParts() { return painParts; }
    public void setPainParts(String v) { this.painParts = v; }
    public String getExerciseName() { return exerciseName; }
    public void setExerciseName(String v) { this.exerciseName = v; }
    public String getNote() { return note; }
    public void setNote(String v) { this.note = v; }
    public String getStatus() { return status; }
    public void setStatus(String v) { this.status = v; }
    public String getReply() { return reply; }
    public void setReply(String v) { this.reply = v; }
    public LocalDateTime getHandledAt() { return handledAt; }
    public void setHandledAt(LocalDateTime v) { this.handledAt = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime v) { this.updatedAt = v; }
}
