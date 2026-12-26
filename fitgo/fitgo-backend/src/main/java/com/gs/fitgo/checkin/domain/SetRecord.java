package com.gs.fitgo.checkin.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** DT-11 逐组重量/次数/RPE 与照片；IDX-05 幂等键唯一。 */
@TableName("t_set_record")
public class SetRecord {

    @TableId(value = "record_id", type = IdType.INPUT)
    private Long recordId;
    @TableField("session_id")
    private Long sessionId;
    @TableField("student_id")
    private Long studentId;
    @TableField("plan_exercise_id")
    private Long planExerciseId;
    @TableField("set_no")
    private Integer setNo;
    @TableField("weight_kg")
    private BigDecimal weightKg;
    @TableField("reps")
    private Integer reps;
    @TableField("rpe")
    private BigDecimal rpe;
    /** 该组后实测组间歇（秒），用于核对计划 rest_sec 与实际恢复是否偏离。 */
    @TableField("rest_actual_sec")
    private Integer restActualSec;
    /** 计时动作本组实际用时（秒），如平板支撑、卷腹；按次数记录时为空。 */
    @TableField("duration_sec")
    private Integer durationSec;
    @TableField("photo_key")
    private String photoKey;
    @TableField("photo_pending")
    private Integer photoPending;
    @TableField("actual_exercise")
    private String actualExercise;
    @TableField("occurred_at")
    private LocalDateTime occurredAt;
    @TableField("idempotency_key")
    private String idempotencyKey;
    @TableField("correction_of")
    private Long correctionOf;
    @TableField("created_at")
    private LocalDateTime createdAt;
    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getRecordId() { return recordId; }
    public void setRecordId(Long v) { this.recordId = v; }
    public Long getSessionId() { return sessionId; }
    public void setSessionId(Long v) { this.sessionId = v; }
    public Long getStudentId() { return studentId; }
    public void setStudentId(Long v) { this.studentId = v; }
    public Long getPlanExerciseId() { return planExerciseId; }
    public void setPlanExerciseId(Long v) { this.planExerciseId = v; }
    public Integer getSetNo() { return setNo; }
    public void setSetNo(Integer v) { this.setNo = v; }
    public BigDecimal getWeightKg() { return weightKg; }
    public void setWeightKg(BigDecimal v) { this.weightKg = v; }
    public Integer getReps() { return reps; }
    public void setReps(Integer v) { this.reps = v; }
    public BigDecimal getRpe() { return rpe; }
    public void setRpe(BigDecimal v) { this.rpe = v; }
    public Integer getRestActualSec() { return restActualSec; }
    public void setRestActualSec(Integer v) { this.restActualSec = v; }
    public Integer getDurationSec() { return durationSec; }
    public void setDurationSec(Integer v) { this.durationSec = v; }
    public String getPhotoKey() { return photoKey; }
    public void setPhotoKey(String v) { this.photoKey = v; }
    public Integer getPhotoPending() { return photoPending; }
    public void setPhotoPending(Integer v) { this.photoPending = v; }
    public LocalDateTime getOccurredAt() { return occurredAt; }
    public void setOccurredAt(LocalDateTime v) { this.occurredAt = v; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String v) { this.idempotencyKey = v; }
    public Long getCorrectionOf() { return correctionOf; }
    public void setCorrectionOf(Long v) { this.correctionOf = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime v) { this.updatedAt = v; }
    public String getActualExercise() { return actualExercise; }
    public void setActualExercise(String v) { this.actualExercise = v; }
}
