package com.gs.fitgo.common.api.dto;

import java.util.List;

/** 动作成绩进步曲线（学员本人 / 教练在授权内查看）：估算 1RM 口径与各动作序列。 */
public class ExerciseCurveView {

    /** 正式组次数上限：仅 1~repCap 次参与 Epley 估算（默认 10）。 */
    public Integer repCap;
    /** 实际统计窗口天数（days 夹紧后的值）。 */
    public Integer windowDays;
    public Integer totalExercises;
    public List<ExerciseCurveExercise> exercises;

    public Integer getRepCap() { return repCap; }
    public void setRepCap(Integer repCap) { this.repCap = repCap; }
    public Integer getWindowDays() { return windowDays; }
    public void setWindowDays(Integer windowDays) { this.windowDays = windowDays; }
    public Integer getTotalExercises() { return totalExercises; }
    public void setTotalExercises(Integer totalExercises) { this.totalExercises = totalExercises; }
    public List<ExerciseCurveExercise> getExercises() { return exercises; }
    public void setExercises(List<ExerciseCurveExercise> exercises) { this.exercises = exercises; }
}
