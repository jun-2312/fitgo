package com.gs.fitgo.common.api.dto;

import java.util.ArrayList;
import java.util.List;

/**
 * 低敏出勤视图：只回答「哪天该练、哪天练过、最近一次是哪天」。
 * 不含重量/次数/逐组明细，因此不挂在 CHECKIN_DETAIL 授权下；教练在服务中关系内即可查看。
 */
public class AttendanceView {

    public Long studentId;
    public String studentName;
    public String windowStart;
    public String windowEnd;
    public Integer windowDays;
    /** 窗口内应练天数（来自日课排期）。 */
    public Integer plannedDays;
    /** 窗口内实际练过的天数。 */
    public Integer doneDays;
    public Integer missedDays;
    public String lastCheckinDate;
    /** 连续打卡天数（截至今天，断档即止）。 */
    public Integer streakDays;
    public List<DayMark> days = new ArrayList<>();
    /** 一句话结论：够不够支撑渐进。 */
    public String note;

    public Long getStudentId() { return studentId; }
    public void setStudentId(Long v) { this.studentId = v; }
    public String getStudentName() { return studentName; }
    public void setStudentName(String v) { this.studentName = v; }
    public String getWindowStart() { return windowStart; }
    public void setWindowStart(String v) { this.windowStart = v; }
    public String getWindowEnd() { return windowEnd; }
    public void setWindowEnd(String v) { this.windowEnd = v; }
    public Integer getWindowDays() { return windowDays; }
    public void setWindowDays(Integer v) { this.windowDays = v; }
    public Integer getPlannedDays() { return plannedDays; }
    public void setPlannedDays(Integer v) { this.plannedDays = v; }
    public Integer getDoneDays() { return doneDays; }
    public void setDoneDays(Integer v) { this.doneDays = v; }
    public Integer getMissedDays() { return missedDays; }
    public void setMissedDays(Integer v) { this.missedDays = v; }
    public String getLastCheckinDate() { return lastCheckinDate; }
    public void setLastCheckinDate(String v) { this.lastCheckinDate = v; }
    public Integer getStreakDays() { return streakDays; }
    public void setStreakDays(Integer v) { this.streakDays = v; }
    public List<DayMark> getDays() { return days; }
    public void setDays(List<DayMark> v) { this.days = v; }
    public String getNote() { return note; }
    public void setNote(String v) { this.note = v; }
}
