package com.gs.fitgo.common.api.dto;

import java.math.BigDecimal;

/** M-05 → M-07 内部结构：某一天的组次汇总（出勤与容量都从这里累加）。 */
public class DailySetStat {

    public String statDate;
    public Integer setsDone;
    public BigDecimal volumeKg;
    public BigDecimal rpeSum;

    public String getStatDate() { return statDate; }
    public void setStatDate(String statDate) { this.statDate = statDate; }
    public Integer getSetsDone() { return setsDone; }
    public void setSetsDone(Integer setsDone) { this.setsDone = setsDone; }
    public BigDecimal getVolumeKg() { return volumeKg; }
    public void setVolumeKg(BigDecimal volumeKg) { this.volumeKg = volumeKg; }
    public BigDecimal getRpeSum() { return rpeSum; }
    public void setRpeSum(BigDecimal rpeSum) { this.rpeSum = rpeSum; }
}
