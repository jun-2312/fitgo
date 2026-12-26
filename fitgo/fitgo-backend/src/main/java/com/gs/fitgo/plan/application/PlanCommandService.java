package com.gs.fitgo.plan.application;

import com.gs.fitgo.common.api.dto.BackfillScheduleDTO;
import com.gs.fitgo.common.api.dto.DispatchDTO;
import com.gs.fitgo.common.api.dto.PlanDraftDTO;
import com.gs.fitgo.common.api.dto.PlanUpdateDTO;
import com.gs.fitgo.common.api.dto.PlanVersionSubmitDTO;
import java.time.LocalDate;
import java.util.Map;

/** M-04 写操作唯一入口：教练主导计划，学员仅确认接收与申请调整。 */
public interface PlanCommandService {
    Map<String, Object> createDraft(Long coachId, PlanDraftDTO dto);
    /** 草稿原地编辑：覆盖周历与动作明细，版本号不变。 */
    Map<String, Object> updateDraft(Long planId, Long coachId, PlanUpdateDTO dto);
    /** 删除草稿（已派发版本不可删）。 */
    void deleteDraft(Long planId, Long coachId);
    Map<String, Object> saveVersion(Long planId, Long coachId, PlanVersionSubmitDTO dto);
    Map<String, Object> dispatch(Long planId, Long coachId, DispatchDTO dto);
    void ack(Long scheduleId, Long studentId);
    /** 打卡成功后由 M-05 回调：日课置为已完成。 */
    void markCheckedIn(Long scheduleId);
    /**
     * 补交打卡定位目标日课：该日期已有日课则直接返回；没有则以 templateScheduleId（或自动选取）
     * 的动作克隆一节补录日课（weekNo=0，不进入计划编制视图，但计入出勤/报告的计划量）。
     */
    BackfillScheduleDTO ensureBackfillSchedule(Long studentId, LocalDate trainDate, Long templateScheduleId);
    /** 打卡记录被学员撤回后，若该日课已无任何有效组，则由 M-05 回调把日课退回「已确认」。 */
    void revertToConfirmed(Long scheduleId);
    /** 把某个版本的计划复制成另一名学员的草稿（模板复用；开局日期默认今天，若第 1 周因此无课则顺延到下周一）。 */
    Map<String, Object> copyToRelation(Long planId, Long coachId, Long targetRelationId, String changeSummary);
}
