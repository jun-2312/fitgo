package com.gs.fitgo.common.api.dto;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 补交打卡的目标日课解析结果：已存在日课直接复用；没有则按模板克隆一节补录日课（weekNo=0）。
 * itemIdMap 把请求里模板动作的 itemId 映射到目标日课的动作 itemId，供 M-05 校验与落库。
 */
public class BackfillScheduleDTO {

    public Long scheduleId;
    public Long planId;
    public String trainDate;
    public boolean created;
    public Map<Long, Long> itemIdMap = new LinkedHashMap<>();

    public Long getScheduleId() { return scheduleId; }
    public void setScheduleId(Long v) { this.scheduleId = v; }
    public Long getPlanId() { return planId; }
    public void setPlanId(Long v) { this.planId = v; }
    public String getTrainDate() { return trainDate; }
    public void setTrainDate(String v) { this.trainDate = v; }
    public boolean isCreated() { return created; }
    public void setCreated(boolean v) { this.created = v; }
    public Map<Long, Long> getItemIdMap() { return itemIdMap; }
    public void setItemIdMap(Map<Long, Long> v) { this.itemIdMap = v; }
}
