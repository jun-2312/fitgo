package com.gs.fitgo.plan.application;

import com.gs.fitgo.common.api.dto.ScheduleAdjustDTO;
import java.util.List;
import java.util.Map;

/** 学员调休申请与教练审批（附属 M-04）：只改日课执行日期，不改计划版本快照。 */
public interface ScheduleAdjustService {
    /** 当前计划周期与已排训练日，供学员选调休日期时区分训练日/休息日。 */
    Map<String, Object> calendar(Long studentId);
    ScheduleAdjustDTO.View apply(Long studentId, ScheduleAdjustDTO.Apply dto);
    ScheduleAdjustDTO.View review(Long adjustId, Long coachId, ScheduleAdjustDTO.Review dto);
    void cancel(Long adjustId, Long studentId);
    List<ScheduleAdjustDTO.View> listForStudent(Long studentId);
    List<ScheduleAdjustDTO.View> listForCoach(Long coachId);
}
