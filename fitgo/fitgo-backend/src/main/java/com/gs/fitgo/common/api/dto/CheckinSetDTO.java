package com.gs.fitgo.common.api.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** 共享契约 DTO（概要设计 5.2），字段与 frontend/src/types/dto.ts 逐项对应。 */
public class CheckinSetDTO {

    public Integer setNo;
    public BigDecimal weightKg;
    public Integer reps;
    public BigDecimal rpe;
    public String photoKey;
    /** 所属计划动作 item_id；旧版页面未传时为空，仍按「会话内组号」落库。 */
    public Long planExerciseId;
    /** 动作名快照，仅用于回显，不参与校验。 */
    public String exerciseName;
    /** 本次实际做的动作（替换/降级时填写），空=按计划动作。 */
    public String actualExercise;
    /** 该组后实测组间歇（秒，0-1800），可选。 */
    public Integer restActualSec;
    /** 计时动作本组实际用时（秒，0-3600），可选；平板支撑等按次数不易体现进步的动作填此项。 */
    public Integer durationSec;

    public Integer getRestActualSec() { return restActualSec; }
    public void setRestActualSec(Integer v) { this.restActualSec = v; }
    public Integer getDurationSec() { return durationSec; }
    public void setDurationSec(Integer v) { this.durationSec = v; }

    public Long getPlanExerciseId() { return planExerciseId; }
    public void setPlanExerciseId(Long planExerciseId) { this.planExerciseId = planExerciseId; }
    public String getActualExercise() { return actualExercise; }
    public void setActualExercise(String actualExercise) { this.actualExercise = actualExercise; }
    public String getExerciseName() { return exerciseName; }
    public void setExerciseName(String exerciseName) { this.exerciseName = exerciseName; }

    public Integer getSetNo() { return setNo; }
    public void setSetNo(Integer setNo) { this.setNo = setNo; }
    public BigDecimal getWeightKg() { return weightKg; }
    public void setWeightKg(BigDecimal weightKg) { this.weightKg = weightKg; }
    public Integer getReps() { return reps; }
    public void setReps(Integer reps) { this.reps = reps; }
    public BigDecimal getRpe() { return rpe; }
    public void setRpe(BigDecimal rpe) { this.rpe = rpe; }
    public String getPhotoKey() { return photoKey; }
    public void setPhotoKey(String photoKey) { this.photoKey = photoKey; }
}
