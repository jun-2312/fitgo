package com.gs.fitgo.relation.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** DT-05 指导关系（RS_01~RS_07 / T-01~T-10），全系统枢纽；active_flag 为生成列不映射。 */
@TableName("t_guidance_relation")
public class GuidanceRelation {

    @TableId(value = "relation_id", type = IdType.INPUT)
    private Long relationId;
    @TableField("student_id")
    private Long studentId;
    @TableField("coach_id")
    private Long coachId;
    @TableField("relation_status")
    private String relationStatus;
    @TableField("source_type")
    private String sourceType;
    @TableField("applicant_confirmed_at")
    private LocalDateTime applicantConfirmedAt;
    @TableField("invitee_confirmed_at")
    private LocalDateTime inviteeConfirmedAt;
    @TableField("cycle_no")
    private Integer cycleNo;
    @TableField("started_at")
    private LocalDateTime startedAt;
    @TableField("ended_at")
    private LocalDateTime endedAt;
    @TableField("end_reason")
    private String endReason;
    @TableField("created_at")
    private LocalDateTime createdAt;
    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getRelationId() { return relationId; }
    public void setRelationId(Long v) { this.relationId = v; }
    public Long getStudentId() { return studentId; }
    public void setStudentId(Long v) { this.studentId = v; }
    public Long getCoachId() { return coachId; }
    public void setCoachId(Long v) { this.coachId = v; }
    public String getRelationStatus() { return relationStatus; }
    public void setRelationStatus(String v) { this.relationStatus = v; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String v) { this.sourceType = v; }
    public LocalDateTime getApplicantConfirmedAt() { return applicantConfirmedAt; }
    public void setApplicantConfirmedAt(LocalDateTime v) { this.applicantConfirmedAt = v; }
    public LocalDateTime getInviteeConfirmedAt() { return inviteeConfirmedAt; }
    public void setInviteeConfirmedAt(LocalDateTime v) { this.inviteeConfirmedAt = v; }
    public Integer getCycleNo() { return cycleNo; }
    public void setCycleNo(Integer v) { this.cycleNo = v; }
    public LocalDateTime getStartedAt() { return startedAt; }
    public void setStartedAt(LocalDateTime v) { this.startedAt = v; }
    public LocalDateTime getEndedAt() { return endedAt; }
    public void setEndedAt(LocalDateTime v) { this.endedAt = v; }
    public String getEndReason() { return endReason; }
    public void setEndReason(String v) { this.endReason = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime v) { this.updatedAt = v; }
}
