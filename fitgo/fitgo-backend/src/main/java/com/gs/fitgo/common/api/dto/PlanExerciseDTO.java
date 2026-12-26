package com.gs.fitgo.common.api.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** 共享契约 DTO（概要设计 5.2），字段与 frontend/src/types/dto.ts 逐项对应。 */
public class PlanExerciseDTO {

    public String exerciseName;
    public String muscleGroup;
    public Integer sets;
    public Integer reps;
    public Integer intensityPct;
    public Integer restSec;

    public String getExerciseName() { return exerciseName; }
    public void setExerciseName(String exerciseName) { this.exerciseName = exerciseName; }
    public String getMuscleGroup() { return muscleGroup; }
    public void setMuscleGroup(String muscleGroup) { this.muscleGroup = muscleGroup; }
    public Integer getSets() { return sets; }
    public void setSets(Integer sets) { this.sets = sets; }
    public Integer getReps() { return reps; }
    public void setReps(Integer reps) { this.reps = reps; }
    public Integer getIntensityPct() { return intensityPct; }
    public void setIntensityPct(Integer intensityPct) { this.intensityPct = intensityPct; }
    public Integer getRestSec() { return restSec; }
    public void setRestSec(Integer restSec) { this.restSec = restSec; }
}
