package com.gs.fitgo.common.api.dto;

import java.util.List;

/**
 * 教练／管理员代学员补交历史打卡（演示／漏记补录）的请求。
 *
 * <p>支持「上月 1 日至今天」内任意一天：若该日期在学员当前计划里还没有日课，
 * 后端会以 templateScheduleId 的动作克隆出一节补录日课（weekNo=0，不影响计划编制视图），
 * 因此不必等计划提前派发到那一天。sets 里的 planExerciseId 填模板日课的 itemId，
 * 后端按克隆映射落到补录日课的动作上。
 */
public class CheckinBackfillDTO {

    /** 补交日期 yyyy-MM-dd，仅允许 [上月 1 日, 今天]。 */
    public String trainDate;
    /** 本次训练总时长（分钟，1-600），可选。 */
    public Integer durationMin;
    /** 动作模板日课（可选）；该日期已有日课时必须与之相同，未填则自动挑最近一节有动作的日课。 */
    public Long templateScheduleId;
    public String idempotencyKey;
    public List<CheckinSetDTO> sets;

    public String getTrainDate() { return trainDate; }
    public void setTrainDate(String v) { this.trainDate = v; }
    public Integer getDurationMin() { return durationMin; }
    public void setDurationMin(Integer v) { this.durationMin = v; }
    public Long getTemplateScheduleId() { return templateScheduleId; }
    public void setTemplateScheduleId(Long v) { this.templateScheduleId = v; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String v) { this.idempotencyKey = v; }
    public List<CheckinSetDTO> getSets() { return sets; }
    public void setSets(List<CheckinSetDTO> v) { this.sets = v; }
}
