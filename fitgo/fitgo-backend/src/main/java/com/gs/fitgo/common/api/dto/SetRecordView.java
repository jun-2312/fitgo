package com.gs.fitgo.common.api.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** 共享契约 DTO（概要设计 5.2），字段与 frontend/src/types/dto.ts 逐项对应。 */
public class SetRecordView {

    /** 该组记录的主键，学员撤回误录时用。 */
    public Long recordId;
    public Integer setNo;
    /** 实际替换动作（空=按计划动作）。 */
    public String actualExercise;
    public Long planExerciseId;
    public BigDecimal weightKg;
    public Integer reps;
    public BigDecimal rpe;
    public BigDecimal estimated1Rm;
    /** 该组实测组间歇（秒）与计时动作实际用时（秒），未记录为空。 */
    public Integer restActualSec;
    public Integer durationSec;
    public String occurredAt;
    /** 本次组上传的训练照片/视频 key；多张时按英文逗号分隔，未上传为空。 */
    public String photoKey;
    /** 多张凭证拆分后的 key 列表（单张时长度 1）；未上传为空。 */
    public List<String> photoKeys;
    /** 带时效签名的私有读取地址（≤5 分钟），由查询时现签；多张时与 photoKeys 同序，photoUrl 为首个。 */
    public String photoUrl;
    public List<String> photoUrls;

    public Long getRecordId() { return recordId; }
    public void setRecordId(Long recordId) { this.recordId = recordId; }
    public String getActualExercise() { return actualExercise; }
    public void setActualExercise(String v) { this.actualExercise = v; }
    public Integer getSetNo() { return setNo; }
    public void setSetNo(Integer setNo) { this.setNo = setNo; }
    public Long getPlanExerciseId() { return planExerciseId; }
    public void setPlanExerciseId(Long planExerciseId) { this.planExerciseId = planExerciseId; }
    public BigDecimal getWeightKg() { return weightKg; }
    public void setWeightKg(BigDecimal weightKg) { this.weightKg = weightKg; }
    public Integer getReps() { return reps; }
    public void setReps(Integer reps) { this.reps = reps; }
    public BigDecimal getRpe() { return rpe; }
    public void setRpe(BigDecimal rpe) { this.rpe = rpe; }
    public BigDecimal getEstimated1Rm() { return estimated1Rm; }
    public void setEstimated1Rm(BigDecimal estimated1Rm) { this.estimated1Rm = estimated1Rm; }
    public Integer getRestActualSec() { return restActualSec; }
    public void setRestActualSec(Integer v) { this.restActualSec = v; }
    public Integer getDurationSec() { return durationSec; }
    public void setDurationSec(Integer v) { this.durationSec = v; }
    public String getOccurredAt() { return occurredAt; }
    public void setOccurredAt(String occurredAt) { this.occurredAt = occurredAt; }
    public String getPhotoKey() { return photoKey; }
    public void setPhotoKey(String photoKey) { this.photoKey = photoKey; }
    public List<String> getPhotoKeys() { return photoKeys; }
    public void setPhotoKeys(List<String> photoKeys) { this.photoKeys = photoKeys; }
    public String getPhotoUrl() { return photoUrl; }
    public void setPhotoUrl(String photoUrl) { this.photoUrl = photoUrl; }
    public List<String> getPhotoUrls() { return photoUrls; }
    public void setPhotoUrls(List<String> photoUrls) { this.photoUrls = photoUrls; }
}
