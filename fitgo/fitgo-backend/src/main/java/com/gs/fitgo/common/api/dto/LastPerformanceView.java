package com.gs.fitgo.common.api.dto;

import java.util.List;

/** 某个动作的「上次成绩」：最近一个训练日（今天之前）的逐组记录，用于打卡页预填。 */
public class LastPerformanceView {

    public String exerciseName;
    public String statDate;
    public List<LastPerformanceSet> sets;

    public String getExerciseName() { return exerciseName; }
    public void setExerciseName(String exerciseName) { this.exerciseName = exerciseName; }
    public String getStatDate() { return statDate; }
    public void setStatDate(String statDate) { this.statDate = statDate; }
    public List<LastPerformanceSet> getSets() { return sets; }
    public void setSets(List<LastPerformanceSet> sets) { this.sets = sets; }
}
