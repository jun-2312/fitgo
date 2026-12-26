package com.gs.fitgo.common.api.dto;

import java.util.List;

/** 单个动作的成绩进步序列：按日期升序的点、首次 / 最近 / 最佳成绩与有效记录次数。 */
public class ExerciseCurveExercise {

    public String exerciseName;
    public ExerciseCurvePoint first;
    public ExerciseCurvePoint latest;
    public ExerciseCurvePoint best;
    public Integer sessions;
    public List<ExerciseCurvePoint> points;

    public String getExerciseName() { return exerciseName; }
    public void setExerciseName(String exerciseName) { this.exerciseName = exerciseName; }
    public ExerciseCurvePoint getFirst() { return first; }
    public void setFirst(ExerciseCurvePoint first) { this.first = first; }
    public ExerciseCurvePoint getLatest() { return latest; }
    public void setLatest(ExerciseCurvePoint latest) { this.latest = latest; }
    public ExerciseCurvePoint getBest() { return best; }
    public void setBest(ExerciseCurvePoint best) { this.best = best; }
    public Integer getSessions() { return sessions; }
    public void setSessions(Integer sessions) { this.sessions = sessions; }
    public List<ExerciseCurvePoint> getPoints() { return points; }
    public void setPoints(List<ExerciseCurvePoint> points) { this.points = points; }
}
