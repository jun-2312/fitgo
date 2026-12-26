package com.gs.fitgo.plan.application;

import com.gs.fitgo.common.api.dto.PlanDetailDTO;
import com.gs.fitgo.common.api.dto.PlanVersionDTO;
import com.gs.fitgo.common.api.dto.PlanWindowStat;
import com.gs.fitgo.common.api.dto.ScheduleView;
import com.gs.fitgo.common.api.dto.StudentScheduleView;
import java.time.LocalDate;
import java.util.List;
import java.util.Collection;
import java.util.Map;

/** M-04 对外只读接口（下游 M-05 只注入本接口）。 */
public interface PlanQueryService {
    ScheduleView findSchedule(Long scheduleId);
    PlanVersionDTO findPlan(Long planId);
    /** 某一版本的完整内容（含按训练日分组的动作明细）。 */
    PlanDetailDTO detail(Long planId);
    List<PlanVersionDTO> versions(Long relationId);
    Map<String, Object> today(Long studentId);
    int plannedSets(Long scheduleId);
    /** 动作 itemId → 计划组数（按动作分组的打卡需要它校验归属与组号）。 */
    Map<Long, Integer> exerciseSets(Long scheduleId);
    /** 该日课归属的学员；找不到返回 null。M-05 用它拦住「拿别人的日课打卡」。 */
    Long scheduleOwner(Long scheduleId);

    /** 同一学员在指定日期已完成日课的计划组数合计（支持一天多次打卡时作为执行率分母）。 */
    int plannedSetsOnDate(Long studentId, LocalDate trainDate);

    /**
     * 学员当前生效计划下的全部日课（按日期升序，含动作明细）。
     * 教练／管理员端补交历史打卡时用它选日期与动作；relationId 为空时回退到该学员的服务中关系。
     */
    List<StudentScheduleView> studentSchedules(Long relationId, Long studentId);

    /**
     * 当前生效计划在观察窗内的计划量：应练天数、计划组数、按肌群与按天的分布。
     * 作为报告里「实练组数」的分母；无生效计划时返回全 0 而不是 null。
     */
    PlanWindowStat windowStat(Long relationId, LocalDate from, LocalDate to);

    /** itemId → 动作名称（导出训练档案时给打卡明细补动作名，只读）。 */
    Map<Long, String> exerciseNames(Collection<Long> itemIds);
}
