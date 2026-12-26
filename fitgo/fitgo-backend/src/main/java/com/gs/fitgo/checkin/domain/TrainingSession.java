package com.gs.fitgo.checkin.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** DT-10 训练会话；同一日课仅一条生效会话。 */
@TableName("t_training_session")
public class TrainingSession {

    @TableId(value = "session_id", type = IdType.INPUT)
    private Long sessionId;
    @TableField("schedule_id")
    private Long scheduleId;
    @TableField("student_id")
    private Long studentId;
    @TableField("plan_version_no")
    private Integer planVersionNo;
    @TableField("start_time")
    private LocalDateTime startTime;
    @TableField("end_time")
    private LocalDateTime endTime;
    @TableField("total_volume_kg")
    private BigDecimal totalVolumeKg;
    /** 本次训练总时长（分钟，学员实测；NULL=未记录）。用于核对是否超量、训练密度是否合理。 */
    @TableField("duration_min")
    private Integer durationMin;
    @TableField("session_status")
    private String sessionStatus;
    @TableField("abandon_reason")
    private String abandonReason;
    /** 乐观锁版本号：提交/撤回/删除会话时以 version 作条件，防止并发互相覆盖。 */
    @TableField("version")
    private Integer version;
    @TableField("created_at")
    private LocalDateTime createdAt;
    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getSessionId() { return sessionId; }
    public void setSessionId(Long v) { this.sessionId = v; }
    public Long getScheduleId() { return scheduleId; }
    public void setScheduleId(Long v) { this.scheduleId = v; }
    public Long getStudentId() { return studentId; }
    public void setStudentId(Long v) { this.studentId = v; }
    public Integer getPlanVersionNo() { return planVersionNo; }
    public void setPlanVersionNo(Integer v) { this.planVersionNo = v; }
    public LocalDateTime getStartTime() { return startTime; }
    public void setStartTime(LocalDateTime v) { this.startTime = v; }
    public LocalDateTime getEndTime() { return endTime; }
    public void setEndTime(LocalDateTime v) { this.endTime = v; }
    public BigDecimal getTotalVolumeKg() { return totalVolumeKg; }
    public void setTotalVolumeKg(BigDecimal v) { this.totalVolumeKg = v; }
    public Integer getDurationMin() { return durationMin; }
    public void setDurationMin(Integer v) { this.durationMin = v; }
    public String getSessionStatus() { return sessionStatus; }
    public void setSessionStatus(String v) { this.sessionStatus = v; }
    public String getAbandonReason() { return abandonReason; }
    public void setAbandonReason(String v) { this.abandonReason = v; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer v) { this.version = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime v) { this.updatedAt = v; }
}
