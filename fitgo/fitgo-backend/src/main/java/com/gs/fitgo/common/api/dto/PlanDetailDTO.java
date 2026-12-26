package com.gs.fitgo.common.api.dto;

import java.util.ArrayList;
import java.util.List;

/**
 * 计划版本完整详情：教练端点开某一版本时展示「这个版本到底练什么」。
 * 只含业务字段，不暴露日课 ID、明细 ID 等技术标识。
 */
public class PlanDetailDTO {

    public Long planId;
    public Integer versionNo;
    public Integer totalWeeks;
    public Integer weeklyDays;
    public String splitPattern;
    public String status;
    public String changeSummary;
    /** 已展开的日课天数（总周数 × 训练日数）。 */
    public Integer scheduleCount;
    /** 训练日集合，1=周一 … 7=周日；未在其中的即休息日。 */
    public List<Integer> trainingDays = new ArrayList<>();
    /** 日课日期区间。 */
    public String startDate;
    public String endDate;
    /** 一周 7 天完整安排（训练日带动作，休息日 rest=true）；等于 weeks 的第 1 周，便于旧前端兼容。 */
    public List<DayPlan> days = new ArrayList<>();
    /** 逐周安排（周期化：每周可不同）。 */
    public List<WeekPlan> weeks = new ArrayList<>();

    public Long getPlanId() { return planId; }
    public void setPlanId(Long v) { this.planId = v; }
    public Integer getVersionNo() { return versionNo; }
    public void setVersionNo(Integer v) { this.versionNo = v; }
    public Integer getTotalWeeks() { return totalWeeks; }
    public void setTotalWeeks(Integer v) { this.totalWeeks = v; }
    public Integer getWeeklyDays() { return weeklyDays; }
    public void setWeeklyDays(Integer v) { this.weeklyDays = v; }
    public String getSplitPattern() { return splitPattern; }
    public void setSplitPattern(String v) { this.splitPattern = v; }
    public String getStatus() { return status; }
    public void setStatus(String v) { this.status = v; }
    public String getChangeSummary() { return changeSummary; }
    public void setChangeSummary(String v) { this.changeSummary = v; }
    public Integer getScheduleCount() { return scheduleCount; }
    public void setScheduleCount(Integer v) { this.scheduleCount = v; }
    public List<Integer> getTrainingDays() { return trainingDays; }
    public void setTrainingDays(List<Integer> v) { this.trainingDays = v; }
    public String getStartDate() { return startDate; }
    public void setStartDate(String v) { this.startDate = v; }
    public String getEndDate() { return endDate; }
    public void setEndDate(String v) { this.endDate = v; }
    public List<DayPlan> getDays() { return days; }
    public void setDays(List<DayPlan> v) { this.days = v; }
    public List<WeekPlan> getWeeks() { return weeks; }
    public void setWeeks(List<WeekPlan> v) { this.weeks = v; }

    /** 单周安排。 */
    public static class WeekPlan {
        public Integer weekNo;
        public List<Integer> trainingDays = new ArrayList<>();
        public List<DayPlan> days = new ArrayList<>();

        public Integer getWeekNo() { return weekNo; }
        public void setWeekNo(Integer v) { this.weekNo = v; }
        public List<Integer> getTrainingDays() { return trainingDays; }
        public void setTrainingDays(List<Integer> v) { this.trainingDays = v; }
        public List<DayPlan> getDays() { return days; }
        public void setDays(List<DayPlan> v) { this.days = v; }
    }

    /** 单个训练日的动作安排；休息日 rest=true 且 items 为空。 */
    public static class DayPlan {
        public Integer dayNo;
        public Boolean rest;
        public List<Item> items = new ArrayList<>();

        public Integer getDayNo() { return dayNo; }
        public void setDayNo(Integer v) { this.dayNo = v; }
        public Boolean getRest() { return rest; }
        public void setRest(Boolean v) { this.rest = v; }
        public List<Item> getItems() { return items; }
        public void setItems(List<Item> v) { this.items = v; }
    }

    /** 动作明细（与前端编辑表格字段一一对应）。 */
    public static class Item {
        public String exerciseName;
        public String muscleGroup;
        public Integer sets;
        public Integer reps;
        public Integer intensityPct;
        public Integer restSec;
        public String warmup;
        public String substitute;
        public String stopCondition;
        public Integer expectedDurationSec;
        public java.math.BigDecimal rpeTarget;

        public String getExerciseName() { return exerciseName; }
        public void setExerciseName(String v) { this.exerciseName = v; }
        public String getMuscleGroup() { return muscleGroup; }
        public void setMuscleGroup(String v) { this.muscleGroup = v; }
        public Integer getSets() { return sets; }
        public void setSets(Integer v) { this.sets = v; }
        public Integer getReps() { return reps; }
        public void setReps(Integer v) { this.reps = v; }
        public Integer getIntensityPct() { return intensityPct; }
        public void setIntensityPct(Integer v) { this.intensityPct = v; }
        public Integer getRestSec() { return restSec; }
        public void setRestSec(Integer v) { this.restSec = v; }
        public String getWarmup() { return warmup; }
        public void setWarmup(String v) { this.warmup = v; }
        public String getSubstitute() { return substitute; }
        public void setSubstitute(String v) { this.substitute = v; }
        public String getStopCondition() { return stopCondition; }
        public void setStopCondition(String v) { this.stopCondition = v; }
        public Integer getExpectedDurationSec() { return expectedDurationSec; }
        public void setExpectedDurationSec(Integer v) { this.expectedDurationSec = v; }
        public java.math.BigDecimal getRpeTarget() { return rpeTarget; }
        public void setRpeTarget(java.math.BigDecimal v) { this.rpeTarget = v; }
    }
}
