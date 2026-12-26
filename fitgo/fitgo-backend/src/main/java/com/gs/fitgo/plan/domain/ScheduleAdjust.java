package com.gs.fitgo.plan.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** 附属：学员调休申请（训练日 ↔ 休息日互换，或单向改期）。 */
@TableName("t_schedule_adjust")
public class ScheduleAdjust {

    @TableId(value = "adjust_id", type = IdType.INPUT)
    private Long adjustId;
    @TableField("relation_id")
    private Long relationId;
    @TableField("student_id")
    private Long studentId;
    @TableField("coach_id")
    private Long coachId;
    @TableField("from_date")
    private LocalDate fromDate;
    @TableField("to_date")
    private LocalDate toDate;
    @TableField("reason")
    private String reason;
    @TableField("status")
    private String status;
    @TableField("reject_reason")
    private String rejectReason;
    @TableField("created_at")
    private LocalDateTime createdAt;
    @TableField("updated_at")
    private LocalDateTime updatedAt;
    @TableField("handled_at")
    private LocalDateTime handledAt;

    public Long getAdjustId() { return adjustId; }
    public void setAdjustId(Long v) { this.adjustId = v; }
    public Long getRelationId() { return relationId; }
    public void setRelationId(Long v) { this.relationId = v; }
    public Long getStudentId() { return studentId; }
    public void setStudentId(Long v) { this.studentId = v; }
    public Long getCoachId() { return coachId; }
    public void setCoachId(Long v) { this.coachId = v; }
    public LocalDate getFromDate() { return fromDate; }
    public void setFromDate(LocalDate v) { this.fromDate = v; }
    public LocalDate getToDate() { return toDate; }
    public void setToDate(LocalDate v) { this.toDate = v; }
    public String getReason() { return reason; }
    public void setReason(String v) { this.reason = v; }
    public String getStatus() { return status; }
    public void setStatus(String v) { this.status = v; }
    public String getRejectReason() { return rejectReason; }
    public void setRejectReason(String v) { this.rejectReason = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime v) { this.updatedAt = v; }
    public LocalDateTime getHandledAt() { return handledAt; }
    public void setHandledAt(LocalDateTime v) { this.handledAt = v; }
}
