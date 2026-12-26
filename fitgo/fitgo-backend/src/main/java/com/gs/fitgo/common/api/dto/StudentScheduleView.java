package com.gs.fitgo.common.api.dto;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 学员某一节日课（t_daily_schedule）及其动作安排（t_plan_exercise）。
 * 供教练／管理员端「补交训练打卡」选择历史日期与动作时使用：
 * 前端按 scheduleId 与 itemId 组装逐组记录，后端仍会校验归属与日期不晚于今天。
 */
public class StudentScheduleView {

    public Long scheduleId;
    public Long planId;
    public String trainDate;
    public Integer weekNo;
    public Integer dayNo;
    public String scheduleStatus;
    public List<PlanItem> items = new ArrayList<>();

    public Long getScheduleId() { return scheduleId; }
    public void setScheduleId(Long v) { this.scheduleId = v; }
    public Long getPlanId() { return planId; }
    public void setPlanId(Long v) { this.planId = v; }
    public String getTrainDate() { return trainDate; }
    public void setTrainDate(String v) { this.trainDate = v; }
    public Integer getWeekNo() { return weekNo; }
    public void setWeekNo(Integer v) { this.weekNo = v; }
    public Integer getDayNo() { return dayNo; }
    public void setDayNo(Integer v) { this.dayNo = v; }
    public String getScheduleStatus() { return scheduleStatus; }
    public void setScheduleStatus(String v) { this.scheduleStatus = v; }
    public List<PlanItem> getItems() { return items; }
    public void setItems(List<PlanItem> v) { this.items = v; }

    /** 日课内的计划动作（字段与前端 PlanItemView 对应）。 */
    public static class PlanItem {
        public Long itemId;
        public Long scheduleId;
        public String exerciseName;
        public String muscleGroup;
        public Integer sets;
        public Integer reps;
        public Integer intensityPct;
        public Integer restSec;
        public BigDecimal rpeTarget;

        public Long getItemId() { return itemId; }
        public void setItemId(Long v) { this.itemId = v; }
        public Long getScheduleId() { return scheduleId; }
        public void setScheduleId(Long v) { this.scheduleId = v; }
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
        public BigDecimal getRpeTarget() { return rpeTarget; }
        public void setRpeTarget(BigDecimal v) { this.rpeTarget = v; }
    }
}
