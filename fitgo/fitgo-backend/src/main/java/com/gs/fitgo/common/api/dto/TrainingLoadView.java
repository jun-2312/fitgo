package com.gs.fitgo.common.api.dto;

/** 训练时长与组间歇实测汇总（M-05 对外只读视图，供 M-07 阶段报告核对训练密度）。 */
public class TrainingLoadView {
    /** 窗口内已记录训练总时长的会话合计（分钟），未填 duration_min 的不计入。 */
    public int totalDurationMin;
    /** 已记录训练总时长的会话数。 */
    public int recordedSessions;
    /** 已记录实测组间歇的组数。 */
    public int restSamples;
    /** 实测组间歇均值（秒），四舍五入取整。 */
    public int avgRestSec;
    /** 计时动作（填了 duration_sec）的组数。 */
    public int timedSets;

    public int getTotalDurationMin() { return totalDurationMin; }
    public void setTotalDurationMin(int v) { this.totalDurationMin = v; }
    public int getRecordedSessions() { return recordedSessions; }
    public void setRecordedSessions(int v) { this.recordedSessions = v; }
    public int getRestSamples() { return restSamples; }
    public void setRestSamples(int v) { this.restSamples = v; }
    public int getAvgRestSec() { return avgRestSec; }
    public void setAvgRestSec(int v) { this.avgRestSec = v; }
    public int getTimedSets() { return timedSets; }
    public void setTimedSets(int v) { this.timedSets = v; }
}
