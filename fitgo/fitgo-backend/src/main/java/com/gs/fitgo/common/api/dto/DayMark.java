package com.gs.fitgo.common.api.dto;

/** 观察窗内的一天：用于出勤日历格。state = DONE / PARTIAL / MISSED / EXTRA / REST / FUTURE。 */
public class DayMark {

    public String statDate;
    public Integer plannedSets;
    public Integer doneSets;
    public String state;

    public String getStatDate() { return statDate; }
    public void setStatDate(String statDate) { this.statDate = statDate; }
    public Integer getPlannedSets() { return plannedSets; }
    public void setPlannedSets(Integer plannedSets) { this.plannedSets = plannedSets; }
    public Integer getDoneSets() { return doneSets; }
    public void setDoneSets(Integer doneSets) { this.doneSets = doneSets; }
    public String getState() { return state; }
    public void setState(String state) { this.state = state; }
}
