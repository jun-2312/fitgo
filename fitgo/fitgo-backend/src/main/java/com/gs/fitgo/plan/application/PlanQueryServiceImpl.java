package com.gs.fitgo.plan.application;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.gs.fitgo.common.api.dto.PauseIntervalView;
import com.gs.fitgo.common.api.dto.PlanDetailDTO;
import com.gs.fitgo.common.api.dto.PlanVersionDTO;
import com.gs.fitgo.common.api.dto.PlanWindowStat;
import com.gs.fitgo.common.api.dto.RelationView;
import com.gs.fitgo.common.api.dto.ScheduleView;
import com.gs.fitgo.common.api.dto.StudentScheduleView;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.common.util.PauseCalendar;
import com.gs.fitgo.plan.domain.DailySchedule;
import com.gs.fitgo.plan.domain.PlanExercise;
import com.gs.fitgo.plan.domain.TrainingPlan;
import com.gs.fitgo.plan.repository.ExerciseMapper;
import com.gs.fitgo.plan.repository.PlanMapper;
import com.gs.fitgo.plan.repository.ScheduleMapper;
import com.gs.fitgo.relation.application.RelationQueryService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
public class PlanQueryServiceImpl implements PlanQueryService {
    private final PlanMapper plans;
    private final ScheduleMapper schedules;
    private final ExerciseMapper exercises;
    private final RelationQueryService relations;

    public PlanQueryServiceImpl(PlanMapper plans, ScheduleMapper schedules, ExerciseMapper exercises,
                                RelationQueryService relations) {
        this.plans = plans;
        this.schedules = schedules;
        this.exercises = exercises;
        this.relations = relations;
    }

    @Override
    public ScheduleView findSchedule(Long scheduleId) {
        return scheduleId == null ? null : view(schedules.selectById(scheduleId));
    }

    @Override
    public int plannedSetsOnDate(Long studentId, LocalDate trainDate) {
        if (studentId == null || trainDate == null) return 0;
        List<Long> ids = schedules.doneScheduleIdsOnDate(studentId, trainDate);
        if (ids.isEmpty()) return 0;
        int total = 0;
        for (PlanExercise e : exercises.selectList(Wrappers.<PlanExercise>lambdaQuery()
                .in(PlanExercise::getScheduleId, ids))) {
            total += e.getSets() == null ? 0 : e.getSets();
        }
        return total;
    }

    @Override
    public PlanVersionDTO findPlan(Long planId) {
        return planId == null ? null : planView(plans.selectById(planId));
    }

    @Override
    public PlanDetailDTO detail(Long planId) {
        TrainingPlan p = planId == null ? null : plans.selectById(planId);
        if (p == null) throw new BizException(ErrorCode.PARAM_INVALID, "计划不存在");
        PlanDetailDTO d = new PlanDetailDTO();
        d.setPlanId(p.getPlanId());
        d.setVersionNo(p.getVersionNo());
        d.setTotalWeeks(p.getTotalWeeks());
        d.setWeeklyDays(p.getWeeklyDays());
        d.setSplitPattern(p.getSplitPattern());
        d.setStatus(p.getStatus());
        d.setChangeSummary(p.getChangeSummary());
        if (p.getStartDate() != null) d.setStartDate(p.getStartDate().toString());

        List<DailySchedule> rows = schedules.selectList(Wrappers.<DailySchedule>lambdaQuery()
                .eq(DailySchedule::getPlanId, planId)
                .orderByAsc(DailySchedule::getTrainDate));
        d.setScheduleCount(rows.size());
        if (!rows.isEmpty()) {
            if (d.getStartDate() == null) d.setStartDate(text(rows.get(0).getTrainDate()));
            d.setEndDate(text(rows.get(rows.size() - 1).getTrainDate()));
        }
        if (rows.isEmpty()) {
            for (int i = 1; i <= 7; i++) {
                PlanDetailDTO.DayPlan day = new PlanDetailDTO.DayPlan();
                day.setDayNo(i);
                day.setRest(true);
                d.getDays().add(day);
            }
            return d;
        }

        // 一次查出所有动作，按日课分组，再按「周 → 周一~周日」组装
        List<Long> ids = new ArrayList<>();
        for (DailySchedule s : rows) ids.add(s.getScheduleId());
        Map<Long, List<PlanExercise>> bySchedule = new LinkedHashMap<>();
        for (PlanExercise e : exercises.selectList(Wrappers.<PlanExercise>lambdaQuery()
                .in(PlanExercise::getScheduleId, ids))) {
            bySchedule.computeIfAbsent(e.getScheduleId(), k -> new ArrayList<>()).add(e);
        }
        Map<Integer, Map<Integer, DailySchedule>> byWeek = new LinkedHashMap<>();
        for (DailySchedule s : rows) {
            if (s.getWeekNo() == null || s.getDayNo() == null) continue;
            byWeek.computeIfAbsent(s.getWeekNo(), k -> new LinkedHashMap<>()).put(s.getDayNo(), s);
        }

        int totalWeeks = p.getTotalWeeks() == null ? byWeek.size() : p.getTotalWeeks();
        for (int w = 1; w <= Math.max(totalWeeks, 1); w++) {
            PlanDetailDTO.WeekPlan wk = new PlanDetailDTO.WeekPlan();
            wk.setWeekNo(w);
            Map<Integer, DailySchedule> dayMap = byWeek.getOrDefault(w, Map.of());
            for (int i = 1; i <= 7; i++) {
                PlanDetailDTO.DayPlan day = new PlanDetailDTO.DayPlan();
                day.setDayNo(i);
                DailySchedule s = dayMap.get(i);
                if (s == null) {
                    day.setRest(true);
                    wk.getDays().add(day);
                    continue;
                }
                day.setRest(false);
                wk.getTrainingDays().add(i);
                for (PlanExercise e : bySchedule.getOrDefault(s.getScheduleId(), List.of())) {
                    PlanDetailDTO.Item it = new PlanDetailDTO.Item();
                    it.setExerciseName(e.getExerciseName());
                    it.setMuscleGroup(e.getMuscleGroup());
                    it.setSets(e.getSets());
                    it.setReps(e.getReps());
                    it.setIntensityPct(e.getIntensityPct());
                    it.setRestSec(e.getRestSec());
                    it.setWarmup(e.getWarmup());
                    it.setSubstitute(e.getSubstitute());
                    it.setStopCondition(e.getStopCondition());
                    it.setExpectedDurationSec(e.getExpectedDurationSec());
                    it.setRpeTarget(e.getRpeTarget());
                    day.getItems().add(it);
                }
                wk.getDays().add(day);
            }
            d.getWeeks().add(wk);
        }
        // 顶层字段取第 1 周，兼容只画一周的旧前端
        if (!d.getWeeks().isEmpty()) {
            d.setDays(d.getWeeks().get(0).getDays());
            d.setTrainingDays(d.getWeeks().get(0).getTrainingDays());
        }
        return d;
    }

    private static String text(LocalDate d) { return d == null ? "" : d.toString(); }

    @Override
    public List<PlanVersionDTO> versions(Long relationId) {
        List<PlanVersionDTO> out = new ArrayList<>();
        if (relationId == null) return out;
        for (TrainingPlan p : plans.selectList(Wrappers.<TrainingPlan>lambdaQuery()
                .eq(TrainingPlan::getRelationId, relationId).orderByDesc(TrainingPlan::getVersionNo))) {
            out.add(planView(p));
        }
        return out;
    }

    /**
     * 今日日课。休息日不生成 DailySchedule，因此过去只返回 schedule=null，前端无法区分
     * 「休息日 / 计划还没开始或已结束 / 完全没有计划」。这里补出 dayType 与计划窗口，
     * 让学员端能把休息日渲染成恢复日提示，而不是空任务。
     * dayType: TRAIN 有课 / REST 窗口内的休息日 / OUT_OF_WINDOW 窗口外 / NO_PLAN 无计划。
     */
    @Override
    public Map<String, Object> today(Long studentId) {
        Map<String, Object> out = new LinkedHashMap<>();
        List<RelationView> rs = relations.listByStudent(studentId);
        RelationView active = rs.stream()
                .filter(r -> "RS_04".equals(r.getRelationStatus()) || "RS_06".equals(r.getRelationStatus()))
                .findFirst().orElse(null);
        out.put("relation", active);
        if (active == null) return noPlan(out);
        TrainingPlan plan = plans.selectOne(Wrappers.<TrainingPlan>lambdaQuery()
                .eq(TrainingPlan::getRelationId, active.getRelationId())
                .eq(TrainingPlan::getStatus, "DISPATCHED")
                .orderByDesc(TrainingPlan::getVersionNo).last("LIMIT 1"));
        if (plan == null) return noPlan(out);
        out.put("planReceivedAt", plan.getReceivedAt() == null ? "" : plan.getReceivedAt().toString());
        out.put("planVersionNo", plan.getVersionNo());

        LocalDate today = LocalDate.now();
        List<DailySchedule> planRows = schedules.selectList(Wrappers.<DailySchedule>lambdaQuery()
                .eq(DailySchedule::getPlanId, plan.getPlanId())
                .orderByAsc(DailySchedule::getTrainDate));
        DailySchedule s = planRows.stream()
                .filter(row -> today.equals(row.getTrainDate()))
                .findFirst().orElse(null);
        out.put("schedule", view(s));
        out.put("items", s == null ? List.of() : exercises.selectList(Wrappers.<PlanExercise>lambdaQuery()
                .eq(PlanExercise::getScheduleId, s.getScheduleId())));
        if (s != null) { out.put("dayType", "TRAIN"); return out; }
        if (planRows.isEmpty()) return noPlan(out);

        LocalDate first = planRows.get(0).getTrainDate();
        LocalDate last = planRows.get(planRows.size() - 1).getTrainDate();
        out.put("planStartDate", text(first));
        out.put("planEndDate", text(last));
        // 下一训练日：第一个不早于今天的日课；已过完则取最后一个，供恢复日引导。
        DailySchedule next = planRows.stream()
                .filter(row -> !row.getTrainDate().isBefore(today))
                .findFirst().orElse(planRows.get(planRows.size() - 1));
        out.put("nextTrainDate", text(next.getTrainDate()));
        out.put("nextWeekNo", next.getWeekNo());
        out.put("dayType", (today.isBefore(first) || today.isAfter(last)) ? "OUT_OF_WINDOW" : "REST");
        return out;
    }

    private Map<String, Object> noPlan(Map<String, Object> out) {
        out.put("schedule", null);
        out.put("items", List.of());
        out.put("dayType", "NO_PLAN");
        return out;
    }

    @Override
    public int plannedSets(Long scheduleId) {
        int n = 0;
        for (Integer v : exerciseSets(scheduleId).values()) n += v == null ? 0 : v;
        return n;
    }

    /** 动作 itemId → 计划组数；M-05 用它校验打卡动作归属并区分每个动作的组号。 */
    @Override
    public Map<Long, Integer> exerciseSets(Long scheduleId) {
        Map<Long, Integer> out = new java.util.LinkedHashMap<>();
        if (scheduleId == null) return out;
        List<PlanExercise> rows = exercises.selectList(Wrappers.<PlanExercise>lambdaQuery()
                .eq(PlanExercise::getScheduleId, scheduleId)
                .orderByAsc(PlanExercise::getItemId));
        for (PlanExercise e : rows) {
            out.put(e.getItemId(), e.getSets() == null ? 0 : e.getSets());
        }
        return out;
    }

    /** 日课 → 计划版本 → 关系 → 学员；任一层缺失都返回 null，调用方按「无权」处理。 */
    @Override
    public Long scheduleOwner(Long scheduleId) {
        DailySchedule s = scheduleId == null ? null : schedules.selectById(scheduleId);
        TrainingPlan p = s == null ? null : plans.selectById(s.getPlanId());
        RelationView r = p == null ? null : relations.findById(p.getRelationId());
        return r == null ? null : r.getStudentId();
    }

    /** 学员当前生效计划下的全部日课（含动作明细），供教练／管理员端补交历史打卡选日期与动作。 */
    @Override
    public List<StudentScheduleView> studentSchedules(Long relationId, Long studentId) {
        List<StudentScheduleView> out = new ArrayList<>();
        if (studentId == null) return out;
        Long rel = relationId;
        if (rel == null) {
            rel = relations.listByStudent(studentId).stream()
                    .filter(r -> "RS_04".equals(r.getRelationStatus()) || "RS_06".equals(r.getRelationStatus()))
                    .map(RelationView::getRelationId).findFirst().orElse(null);
        }
        if (rel == null) return out;
        TrainingPlan plan = plans.selectOne(Wrappers.<TrainingPlan>lambdaQuery()
                .eq(TrainingPlan::getRelationId, rel)
                .eq(TrainingPlan::getStatus, "DISPATCHED")
                .orderByDesc(TrainingPlan::getVersionNo).last("LIMIT 1"));
        if (plan == null) return out;
        List<DailySchedule> rows = schedules.selectList(Wrappers.<DailySchedule>lambdaQuery()
                .eq(DailySchedule::getPlanId, plan.getPlanId())
                .orderByAsc(DailySchedule::getTrainDate));
        if (rows.isEmpty()) return out;
        List<Long> ids = new ArrayList<>();
        for (DailySchedule s : rows) ids.add(s.getScheduleId());
        Map<Long, List<PlanExercise>> bySchedule = new LinkedHashMap<>();
        for (PlanExercise e : exercises.selectList(Wrappers.<PlanExercise>lambdaQuery()
                .in(PlanExercise::getScheduleId, ids)
                .orderByAsc(PlanExercise::getItemId))) {
            bySchedule.computeIfAbsent(e.getScheduleId(), k -> new ArrayList<>()).add(e);
        }
        for (DailySchedule s : rows) {
            StudentScheduleView v = new StudentScheduleView();
            v.setScheduleId(s.getScheduleId());
            v.setPlanId(s.getPlanId());
            v.setTrainDate(s.getTrainDate() == null ? "" : s.getTrainDate().toString());
            v.setWeekNo(s.getWeekNo());
            v.setDayNo(s.getDayNo());
            v.setScheduleStatus(s.getScheduleStatus());
            for (PlanExercise e : bySchedule.getOrDefault(s.getScheduleId(), List.of())) {
                StudentScheduleView.PlanItem it = new StudentScheduleView.PlanItem();
                it.setItemId(e.getItemId());
                it.setScheduleId(e.getScheduleId());
                it.setExerciseName(e.getExerciseName());
                it.setMuscleGroup(e.getMuscleGroup());
                it.setSets(e.getSets());
                it.setReps(e.getReps());
                it.setIntensityPct(e.getIntensityPct());
                it.setRestSec(e.getRestSec());
                it.setRpeTarget(e.getRpeTarget());
                v.getItems().add(it);
            }
            out.add(v);
        }
        return out;
    }

    /** 窗口内所有「已派发过」版本的计划量（含归档）；无计划时返回全 0 的统计对象。 */
    @Override
    public PlanWindowStat windowStat(Long relationId, LocalDate from, LocalDate to) {
        PlanWindowStat st = new PlanWindowStat();
        st.setPlannedDays(0);
        st.setPlannedSets(0);
        if (relationId == null || from == null || to == null) return st;
        // 分母必须纳入所有已派发过的版本（DISPATCHED + ARCHIVED）：教练换版时旧版被归档，
        // 若只算最新 DISPATCHED，学员按旧版独有日课完成的打卡会让执行率被高估（分子有、分母无）。
        List<TrainingPlan> versions = plans.selectList(Wrappers.<TrainingPlan>lambdaQuery()
                .eq(TrainingPlan::getRelationId, relationId)
                .in(TrainingPlan::getStatus, List.of("DISPATCHED", "ARCHIVED"))
                .orderByAsc(TrainingPlan::getVersionNo));
        if (versions.isEmpty()) return st;

        // 同一训练日可能被多个版本都排了课，按版本号升序写入、后写覆盖前写，
        // 即同一天只取最新版本的一条，既保留旧版独有日课，又避免同一天重复计入分母。
        Map<String, DailySchedule> byDate = new LinkedHashMap<>();
        for (TrainingPlan p : versions) {
            List<DailySchedule> rows = schedules.selectList(Wrappers.<DailySchedule>lambdaQuery()
                    .eq(DailySchedule::getPlanId, p.getPlanId())
                    .ge(DailySchedule::getTrainDate, from)
                    .le(DailySchedule::getTrainDate, to)
                    .orderByAsc(DailySchedule::getTrainDate));
            for (DailySchedule s : rows) {
                if (s.getTrainDate() != null) byDate.put(s.getTrainDate().toString(), s);
            }
        }
        if (byDate.isEmpty()) return st;

        // 暂停期口径：关系处于 RS_05 的日期整天豁免——暂停期间排好的日课不计入应练天数 / 计划组数分母，
        // 避免学员因暂停没练被算成缺勤、执行率被拉低；学员暂停期自己练了仍照常计入实练（分子不受影响）。
        List<PauseIntervalView> pauses = relations == null ? List.of() : relations.pauseIntervals(relationId);

        List<Long> ids = new ArrayList<>();
        for (DailySchedule s : byDate.values()) ids.add(s.getScheduleId());
        Map<Long, List<PlanExercise>> bySchedule = new LinkedHashMap<>();
        for (PlanExercise e : exercises.selectList(Wrappers.<PlanExercise>lambdaQuery()
                .in(PlanExercise::getScheduleId, ids)
                .orderByAsc(PlanExercise::getItemId))) {
            bySchedule.computeIfAbsent(e.getScheduleId(), k -> new ArrayList<>()).add(e);
        }
        for (Map.Entry<String, DailySchedule> entry : byDate.entrySet()) {
            DailySchedule s = entry.getValue();
            if (s.getTrainDate() != null && PauseCalendar.coversDay(pauses, s.getTrainDate())) continue;
            int daySets = 0;
            for (PlanExercise e : bySchedule.getOrDefault(s.getScheduleId(), List.of())) {
                int n = e.getSets() == null ? 0 : e.getSets();
                daySets += n;
                String mg = e.getMuscleGroup() == null ? "" : e.getMuscleGroup().trim();
                st.getMuscleSets().merge(mg, n, Integer::sum);
            }
            if (daySets > 0) st.setPlannedDays(st.getPlannedDays() + 1);
            st.setPlannedSets(st.getPlannedSets() + daySets);
            st.getDailySets().merge(s.getTrainDate().toString(), daySets, Integer::sum);
        }
        return st;
    }

    static ScheduleView view(DailySchedule s) {        if (s == null) return null;
        ScheduleView v = new ScheduleView();
        v.setScheduleId(s.getScheduleId());
        v.setPlanId(s.getPlanId());
        v.setTrainDate(s.getTrainDate() == null ? "" : s.getTrainDate().toString());
        v.setWeekNo(s.getWeekNo());
        v.setDayNo(s.getDayNo());
        v.setScheduleStatus(s.getScheduleStatus());
        v.setPostponeCnt(s.getPostponeCnt());
        v.setReminderAt(s.getReminderAt() == null ? "" : s.getReminderAt().toString());
        return v;
    }

    static PlanVersionDTO planView(TrainingPlan p) {
        if (p == null) return null;
        PlanVersionDTO d = new PlanVersionDTO();
        d.setPlanId(p.getPlanId());
        d.setVersionNo(p.getVersionNo());
        d.setTotalWeeks(p.getTotalWeeks());
        d.setSplitPattern(p.getSplitPattern());
        d.setWeeklyDays(p.getWeeklyDays());
        d.setStartDate(p.getStartDate() == null ? null : p.getStartDate().toString());
        d.setStatus(p.getStatus());
        d.setChangeSummary(p.getChangeSummary());
        return d;
    }

    @Override
    public Map<Long, String> exerciseNames(java.util.Collection<Long> itemIds) {
        Map<Long, String> out = new LinkedHashMap<>();
        if (itemIds == null || itemIds.isEmpty()) return out;
        List<Long> ids = new ArrayList<>();
        for (Long id : itemIds) if (id != null) ids.add(id);
        if (ids.isEmpty()) return out;
        for (PlanExercise e : exercises.selectBatchIds(ids)) {
            out.put(e.getItemId(), e.getExerciseName());
        }
        return out;
    }
}
