package com.gs.fitgo.plan.application;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.gs.fitgo.common.api.dto.BackfillScheduleDTO;
import com.gs.fitgo.common.api.dto.DispatchDTO;
import com.gs.fitgo.common.api.dto.PlanDraftDTO;
import com.gs.fitgo.common.api.dto.PlanUpdateDTO;
import com.gs.fitgo.common.api.dto.PlanVersionSubmitDTO;
import com.gs.fitgo.common.api.dto.PlanWeekDTO;
import com.gs.fitgo.common.api.dto.RelationView;
import com.gs.fitgo.common.dict.DictService;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.common.notify.NotifyService;
import com.gs.fitgo.common.util.SnowflakeId;
import com.gs.fitgo.plan.domain.DailySchedule;
import com.gs.fitgo.plan.domain.PlanExercise;
import com.gs.fitgo.plan.domain.TrainingPlan;
import com.gs.fitgo.plan.repository.ExerciseMapper;
import com.gs.fitgo.plan.repository.PlanMapper;
import com.gs.fitgo.plan.repository.ScheduleMapper;
import com.gs.fitgo.profile.application.ProfileQueryService;
import com.gs.fitgo.common.api.dto.ProfileDTO;
import com.gs.fitgo.relation.application.RelationQueryService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/** 教练主导计划：版本不可变，调整生成新版本；派发日课并注册提醒。 */
@Service
public class PlanCommandServiceImpl implements PlanCommandService {
    private final PlanMapper plans;
    private final ScheduleMapper schedules;
    private final ExerciseMapper exercises;
    private final RelationQueryService relations;
    private final NotifyService notify;
    /** 可选注入：排课时按学员关节禁忌做软拦截提示（不替代教练判断）。 */
    private ProfileQueryService profiles;

    public PlanCommandServiceImpl(PlanMapper plans, ScheduleMapper schedules, ExerciseMapper exercises,
                                  RelationQueryService relations, NotifyService notify) {
        this.plans = plans;
        this.schedules = schedules;
        this.exercises = exercises;
        this.relations = relations;
        this.notify = notify;
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    public void setProfiles(ProfileQueryService profiles) { this.profiles = profiles; }

    @Override
    @Transactional
    public Map<String, Object> createDraft(Long coachId, PlanDraftDTO dto) {
        if (dto == null || dto.getRelationId() == null) throw new BizException(ErrorCode.PARAM_INVALID);
        checkRelation(dto.getRelationId(), coachId);
        if (dto.getTotalWeeks() == null || dto.getTotalWeeks() < 1 || dto.getTotalWeeks() > 52) {
            throw new BizException(ErrorCode.PARAM_INVALID, "训练周期 1-52");
        }
        List<Integer> trainingDays = resolveDays(dto.getTrainingDays(), dto.getWeeklyDays(), dto.getItems());
        if (trainingDays.isEmpty()) throw new BizException(ErrorCode.PARAM_INVALID, "至少选择 1 个训练日");
        LocalDate start = resolveStart(dto.getStartDate(), null);
        List<Integer> effectiveDays = requireStartDays(firstWeekDays(dto.getWeeks(), trainingDays), start);
        LocalDateTime now = LocalDateTime.now();
        TrainingPlan p = new TrainingPlan();
        p.setPlanId(SnowflakeId.next());
        p.setRelationId(dto.getRelationId());
        p.setVersionNo(nextVersion(dto.getRelationId()));
        p.setTotalWeeks(dto.getTotalWeeks());
        p.setSplitPattern(dto.getSplitPattern() == null ? "全身分化" : dto.getSplitPattern());
        p.setWeeklyDays(effectiveDays.size());
        p.setStartDate(start);
        p.setStatus("DRAFT");
        p.setChangeSummary(dto.getChangeSummary());
        p.setCreatedBy(coachId);
        p.setCreatedAt(now);
        p.setUpdatedAt(now);
        plans.insert(p);
        // 草稿阶段就把动作明细写进日课：教练随时能回看这份草稿练什么；派发前学员端不可见
        int scheduleCount = expand(p, dto.getWeeks(), trainingDays, dto.getItems(), start, now);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("planId", p.getPlanId());
        out.put("versionNo", p.getVersionNo());
        out.put("scheduleCount", scheduleCount);
        out.put("trainingDays", effectiveDays);
        out.put("jointWarnings", jointWarnings(dto.getRelationId(), dto.getWeeks() == null ? dto.getItems() : null));
        return out;
    }

    @Override
    @Transactional
    public Map<String, Object> updateDraft(Long planId, Long coachId, PlanUpdateDTO dto) {
        TrainingPlan p = need(planId);
        if (!coachId.equals(p.getCreatedBy())) throw new BizException(ErrorCode.FORBIDDEN_ROLE);
        if (!"DRAFT".equals(p.getStatus())) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "已派发的版本只读，不能原地修改；请创建新版本");
        }
        Integer weeks = dto == null || dto.getTotalWeeks() == null ? p.getTotalWeeks() : dto.getTotalWeeks();
        if (weeks == null || weeks < 1 || weeks > 52) throw new BizException(ErrorCode.PARAM_INVALID, "训练周期 1-52");
        List<Integer> fallbackDays = resolveDays(
                dto == null ? null : dto.getTrainingDays(), p.getWeeklyDays(), dto == null ? null : dto.getItems());
        if (fallbackDays.isEmpty()) throw new BizException(ErrorCode.PARAM_INVALID, "至少选择 1 个训练日");

        LocalDate start = resolveStart(dto == null ? null : dto.getStartDate(), p.getStartDate());
        List<Integer> effectiveDays = requireStartDays(
                firstWeekDays(dto == null ? null : dto.getWeeks(), fallbackDays), start);
        LocalDateTime now = LocalDateTime.now();
        // 先以「仍为 DRAFT」为条件占位：若刚被并发派发，直接 40905，避免覆盖已派发的只读版本
        int claim = plans.update(null, Wrappers.<TrainingPlan>lambdaUpdate()
                .eq(TrainingPlan::getPlanId, planId)
                .eq(TrainingPlan::getStatus, "DRAFT")
                .set(TrainingPlan::getUpdatedAt, now));
        if (claim <= 0) throw new BizException(ErrorCode.STATE_CONFLICT, "计划状态已发生变化（可能已被派发），请刷新后重试");
        clearSchedules(planId);                       // 草稿可反复覆盖：先清空旧日课与动作
        p.setTotalWeeks(weeks);
        p.setSplitPattern(dto == null || dto.getSplitPattern() == null ? p.getSplitPattern() : dto.getSplitPattern());
        p.setWeeklyDays(effectiveDays.size());
        p.setStartDate(start);
        p.setChangeSummary(dto == null ? p.getChangeSummary() : dto.getChangeSummary());
        p.setUpdatedAt(now);
        plans.updateById(p);
        int scheduleCount = expand(p, dto == null ? null : dto.getWeeks(), fallbackDays,
                dto == null ? null : dto.getItems(), start, now);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("planId", p.getPlanId());
        out.put("versionNo", p.getVersionNo());
        out.put("scheduleCount", scheduleCount);
        out.put("trainingDays", effectiveDays);
        out.put("jointWarnings", jointWarnings(p.getRelationId(),
                dto == null ? null : (dto.getWeeks() == null ? dto.getItems() : null)));
        return out;
    }

    @Override
    @Transactional
    public void deleteDraft(Long planId, Long coachId) {
        TrainingPlan p = need(planId);
        if (!coachId.equals(p.getCreatedBy())) throw new BizException(ErrorCode.FORBIDDEN_ROLE);
        if (!"DRAFT".equals(p.getStatus())) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "已派发的版本不能删除（学员端已有日课）");
        }
        // 条件删除：与并发派发竞争时，只有先删成功的一方生效，另一方报 40905，不会删掉已派发版本
        int gone = plans.delete(Wrappers.<TrainingPlan>lambdaQuery()
                .eq(TrainingPlan::getPlanId, planId)
                .eq(TrainingPlan::getStatus, "DRAFT"));
        if (gone <= 0) throw new BizException(ErrorCode.STATE_CONFLICT, "计划状态已发生变化，请刷新后重试");
        clearSchedules(planId);
    }

    private void clearSchedules(Long planId) {
        List<DailySchedule> old = schedules.selectList(Wrappers.<DailySchedule>lambdaQuery()
                .eq(DailySchedule::getPlanId, planId));
        if (old.isEmpty()) return;
        List<Long> ids = new ArrayList<>();
        for (DailySchedule s : old) ids.add(s.getScheduleId());
        exercises.delete(Wrappers.<PlanExercise>lambdaQuery().in(PlanExercise::getScheduleId, ids));
        schedules.delete(Wrappers.<DailySchedule>lambdaQuery().eq(DailySchedule::getPlanId, planId));
    }

    @Override
    @Transactional
    public Map<String, Object> saveVersion(Long planId, Long coachId, PlanVersionSubmitDTO dto) {
        TrainingPlan base = need(planId);
        if (!coachId.equals(base.getCreatedBy())) throw new BizException(ErrorCode.FORBIDDEN_ROLE);
        if ("DISPATCHED".equals(base.getStatus())) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "已派发版本只读，请生成新版本");
        }
        LocalDateTime now = LocalDateTime.now();
        Integer weeks = dto == null || dto.getTotalWeeks() == null ? base.getTotalWeeks() : dto.getTotalWeeks();
        if (weeks == null || weeks < 1 || weeks > 52) throw new BizException(ErrorCode.PARAM_INVALID, "训练周期 1-52");
        List<Integer> trainingDays = dto != null && dto.getTrainingDays() != null && !dto.getTrainingDays().isEmpty()
                ? resolveDays(dto.getTrainingDays(), null, dto.getItems())
                : daysOf(base.getPlanId(), base.getWeeklyDays());
        if (trainingDays.isEmpty()) throw new BizException(ErrorCode.PARAM_INVALID, "至少选择 1 个训练日");
        LocalDate start = resolveStart(dto == null ? null : dto.getStartDate(), null);
        List<Integer> effectiveDays = requireStartDays(firstWeekDays(dto == null ? null : dto.getWeeks(), trainingDays), start);
        TrainingPlan p = new TrainingPlan();
        p.setPlanId(SnowflakeId.next());
        p.setRelationId(base.getRelationId());
        p.setVersionNo(nextVersion(base.getRelationId()));
        p.setTotalWeeks(weeks);
        p.setSplitPattern(dto == null || dto.getSplitPattern() == null ? base.getSplitPattern() : dto.getSplitPattern());
        p.setWeeklyDays(effectiveDays.size());
        p.setStartDate(start);
        p.setStatus("DRAFT");
        p.setChangeSummary(dto == null ? null : dto.getChangeSummary());
        p.setCreatedBy(coachId);
        p.setCreatedAt(now);
        p.setUpdatedAt(now);
        plans.insert(p);
        int scheduleCount = expand(p, dto == null ? null : dto.getWeeks(), trainingDays,
                dto == null ? null : dto.getItems(), start, now);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("planId", p.getPlanId());
        out.put("versionNo", p.getVersionNo());
        out.put("scheduleCount", scheduleCount);
        out.put("trainingDays", trainingDays);
        out.put("jointWarnings", jointWarnings(base.getRelationId(),
                dto == null ? null : (dto.getWeeks() == null ? dto.getItems() : null)));
        return out;
    }

    @Override
    @Transactional
    public Map<String, Object> dispatch(Long planId, Long coachId, DispatchDTO dto) {
        TrainingPlan p = need(planId);
        if (!coachId.equals(p.getCreatedBy())) throw new BizException(ErrorCode.FORBIDDEN_ROLE);
        if (!"DRAFT".equals(p.getStatus())) throw new BizException(ErrorCode.STATE_CONFLICT);
        LocalDateTime now = LocalDateTime.now();
        // 状态迁移用「原状态为条件」的条件更新一次性抢占 DRAFT → DISPATCHED：
        // 并发双击派发时只有一个请求能把影响行数拿到 1，另一个直接报 40905，不会重复归档/重复通知。
        int claimed = plans.update(null, Wrappers.<TrainingPlan>lambdaUpdate()
                .eq(TrainingPlan::getPlanId, planId)
                .eq(TrainingPlan::getStatus, "DRAFT")
                .set(TrainingPlan::getStatus, "DISPATCHED")
                .set(TrainingPlan::getUpdatedAt, now));
        if (claimed <= 0) throw new BizException(ErrorCode.STATE_CONFLICT, "计划状态已发生变化，请刷新后重试");
        // 同一关系只保留一个生效版本：新版本派发时归档旧 DISPATCHED，
        // 否则「最新 DISPATCHED」在多个版本间摇摆，会导致计划统计与打卡动作错位。
        List<TrainingPlan> previous = plans.selectList(Wrappers.<TrainingPlan>lambdaQuery()
                .eq(TrainingPlan::getRelationId, p.getRelationId())
                .eq(TrainingPlan::getStatus, "DISPATCHED")
                .ne(TrainingPlan::getPlanId, planId));
        LocalDate today = LocalDate.now();
        for (TrainingPlan old : previous) {
            // 旧版归档同样按原状态条件更新：已被并发归档/作废的版本不会覆盖成别的状态
            plans.update(null, Wrappers.<TrainingPlan>lambdaUpdate()
                    .eq(TrainingPlan::getPlanId, old.getPlanId())
                    .eq(TrainingPlan::getStatus, "DISPATCHED")
                    .set(TrainingPlan::getStatus, "ARCHIVED")
                    .set(TrainingPlan::getUpdatedAt, now));
            // 旧版「今天及以后、尚未完成」的日课随换版作废：否则学员换了新版后，
            // 这些旧日课既不会出现在今日任务里，也仍被计入执行率分母，把完课率拉低。
            // 已打卡完成（DONE）的日课保留，作为历史执行记录。
            schedules.delete(Wrappers.<DailySchedule>lambdaQuery()
                    .eq(DailySchedule::getPlanId, old.getPlanId())
                    .ge(DailySchedule::getTrainDate, today)
                    .ne(DailySchedule::getScheduleStatus, "DONE"));
        }
        List<DailySchedule> rows = schedules.selectList(Wrappers.<DailySchedule>lambdaQuery()
                .eq(DailySchedule::getPlanId, planId));
        for (DailySchedule s : rows) {
            if (s.getReminderAt() == null) s.setReminderAt(LocalTime.of(9, 0));
            s.setUpdatedAt(now);
            schedules.updateById(s);
        }
        RelationView r = relations.findById(p.getRelationId());
        if (r != null) notify.pushTo(r.getStudentId(), "PLAN_DISPATCH", "教练已派发第 " + p.getVersionNo() + " 版训练计划");
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("planId", planId);
        out.put("status", "DISPATCHED");
        out.put("scheduleCount", rows.size());
        if (profiles != null && !rows.isEmpty()) {
            List<Long> sids = new ArrayList<>();
            for (DailySchedule s : rows) sids.add(s.getScheduleId());
            java.util.Set<String> names = new java.util.LinkedHashSet<>();
            for (PlanExercise e : exercises.selectList(Wrappers.<PlanExercise>lambdaQuery()
                    .in(PlanExercise::getScheduleId, sids))) {
                if (e.getExerciseName() != null) names.add(e.getExerciseName());
            }
            List<Map<String, Object>> checkItems = new ArrayList<>();
            for (String n : names) checkItems.add(Map.of("exerciseName", n));
            out.put("jointWarnings", jointWarnings(p.getRelationId(), checkItems));
        }
        return out;
    }

    @Override
    @Transactional
    public void ack(Long scheduleId, Long studentId) {
        DailySchedule s = scheduleId == null ? null : schedules.selectById(scheduleId);
        if (s == null) throw new BizException(ErrorCode.PARAM_INVALID, "日课不存在");
        TrainingPlan p = plans.selectById(s.getPlanId());
        if (p == null) throw new BizException(ErrorCode.PARAM_INVALID, "计划不存在");
        RelationView r = relations.findById(p.getRelationId());
        if (r == null || !studentId.equals(r.getStudentId())) {
            throw new BizException(ErrorCode.FORBIDDEN_ROLE, "这节课不属于你，无法确认");
        }
        if (!"DISPATCHED".equals(p.getStatus())) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "该计划尚未派发，无需确认");
        }
        LocalDateTime now = LocalDateTime.now();
        if (p.getReceivedAt() == null) {              // 只记第一次确认时间，重复确认不刷新
            // 条件更新：只有 received_at 仍为空才写，并发重复确认不会互相覆盖首次确认时间
            plans.update(null, Wrappers.<TrainingPlan>lambdaUpdate()
                    .eq(TrainingPlan::getPlanId, p.getPlanId())
                    .isNull(TrainingPlan::getReceivedAt)
                    .set(TrainingPlan::getReceivedAt, now)
                    .set(TrainingPlan::getUpdatedAt, now));
        }
        // 一次确认覆盖整个版本：同一计划下待确认的日课一起置为已确认，学员不必每天再点一次
        List<DailySchedule> rows = schedules.selectList(Wrappers.<DailySchedule>lambdaQuery()
                .eq(DailySchedule::getPlanId, p.getPlanId())
                .eq(DailySchedule::getScheduleStatus, "PENDING"));
        for (DailySchedule x : rows) {
            // 只把仍为 PENDING 的日课改成 CONFIRMED，避免并发打卡已置 DONE 的日课被覆盖回 CONFIRMED
            schedules.update(null, Wrappers.<DailySchedule>lambdaUpdate()
                    .eq(DailySchedule::getScheduleId, x.getScheduleId())
                    .eq(DailySchedule::getScheduleStatus, "PENDING")
                    .set(DailySchedule::getScheduleStatus, "CONFIRMED")
                    .set(DailySchedule::getUpdatedAt, now));
        }
        notify.pushTo(studentId, "SCHEDULE_ACK",
                "已确认接收第 " + p.getVersionNo() + " 版训练计划（" + rows.size() + " 个训练日）");
    }

    /** 打卡成功后把日课置为已完成；打卡是唯一入口，状态不靠学员手点。条件更新：已完成的不再重复写。 */
    @Override
    @Transactional
    public void markCheckedIn(Long scheduleId) {
        if (scheduleId == null) return;
        schedules.update(null, Wrappers.<DailySchedule>lambdaUpdate()
                .eq(DailySchedule::getScheduleId, scheduleId)
                .ne(DailySchedule::getScheduleStatus, "DONE")
                .set(DailySchedule::getScheduleStatus, "DONE")
                .set(DailySchedule::getUpdatedAt, LocalDateTime.now()));
    }

    /**
     * 补交打卡定位日课：
     * 1) 该日期在现役计划里已有日课（含之前补录生成的）→ 直接复用，动作按其 itemId 原样映射；
     * 2) 没有 → 克隆模板日课的动作生成一节「补录日课」，weekNo=0 让它不进入按周渲染的计划编制视图，
     *    但 windowStat/出勤仍能按 train_date 计入计划量，报告口径保持一致。
     */
    @Override
    @Transactional
    public BackfillScheduleDTO ensureBackfillSchedule(Long studentId, LocalDate trainDate, Long templateScheduleId) {
        if (studentId == null || trainDate == null) throw new BizException(ErrorCode.PARAM_INVALID);
        RelationView rel = relations.listByStudent(studentId).stream()
                .filter(r -> "RS_04".equals(r.getRelationStatus()) || "RS_06".equals(r.getRelationStatus()))
                .findFirst().orElse(null);
        if (rel == null) throw new BizException(ErrorCode.RELATION_INVALID, "学员没有服务中的指导关系，无法补交");
        TrainingPlan plan = plans.selectOne(Wrappers.<TrainingPlan>lambdaQuery()
                .eq(TrainingPlan::getRelationId, rel.getRelationId())
                .eq(TrainingPlan::getStatus, "DISPATCHED")
                .orderByDesc(TrainingPlan::getVersionNo).last("LIMIT 1"));
        if (plan == null) throw new BizException(ErrorCode.STATE_CONFLICT, "学员当前没有已派发的计划，无法补交");
        List<DailySchedule> planRows = schedules.selectList(Wrappers.<DailySchedule>lambdaQuery()
                .eq(DailySchedule::getPlanId, plan.getPlanId())
                .orderByAsc(DailySchedule::getTrainDate));
        // 一天可多次打卡：未完成的当日日课直接复用；已完成则新建一节补录日课，追加一次训练而不是覆盖
        DailySchedule existing = planRows.stream()
                .filter(s -> trainDate.equals(s.getTrainDate()) && !"DONE".equals(s.getScheduleStatus()))
                .findFirst().orElse(null);
        if (existing != null) {
            if (templateScheduleId != null && !templateScheduleId.equals(existing.getScheduleId())) {
                throw new BizException(ErrorCode.PARAM_INVALID, "该日期已有日课，请按当日日课的动作补交");
            }
            BackfillScheduleDTO out = targetOf(existing, false);
            for (PlanExercise e : exercisesOf(existing.getScheduleId())) {
                out.getItemIdMap().put(e.getItemId(), e.getItemId());
            }
            return out;
        }
        Map<Long, List<PlanExercise>> itemsBySchedule = new LinkedHashMap<>();
        if (!planRows.isEmpty()) {
            List<Long> ids = new ArrayList<>();
            for (DailySchedule s : planRows) ids.add(s.getScheduleId());
            for (PlanExercise e : exercises.selectList(Wrappers.<PlanExercise>lambdaQuery()
                    .in(PlanExercise::getScheduleId, ids).orderByAsc(PlanExercise::getItemId))) {
                itemsBySchedule.computeIfAbsent(e.getScheduleId(), k -> new ArrayList<>()).add(e);
            }
        }
        DailySchedule template = null;
        if (templateScheduleId != null) {
            for (DailySchedule s : planRows) if (templateScheduleId.equals(s.getScheduleId())) template = s;
            if (template == null) throw new BizException(ErrorCode.PARAM_INVALID, "模板日课不属于学员当前计划");
        } else {
            // 自动挑模板：优先不晚于补交日期的最近一节有动作日课，否则取最早一节有动作日课
            DailySchedule firstWithItems = null;
            for (DailySchedule s : planRows) {
                if (itemsBySchedule.getOrDefault(s.getScheduleId(), List.of()).isEmpty()) continue;
                if (firstWithItems == null) firstWithItems = s;
                if (!s.getTrainDate().isAfter(trainDate)) template = s;
            }
            if (template == null) template = firstWithItems;
        }
        List<PlanExercise> srcItems = template == null ? List.of()
                : itemsBySchedule.getOrDefault(template.getScheduleId(), List.of());
        if (srcItems.isEmpty()) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "该学员当前计划没有可用的动作模板，无法补交");
        }
        LocalDateTime now = LocalDateTime.now();
        DailySchedule s = new DailySchedule();
        s.setScheduleId(SnowflakeId.next());
        s.setPlanId(plan.getPlanId());
        s.setTrainDate(trainDate);
        s.setWeekNo(0);                                  // 补录日课：不进「按周」渲染的计划编制视图
        s.setDayNo(trainDate.getDayOfWeek().getValue());
        s.setPostponeCnt(0);
        s.setScheduleStatus("CONFIRMED");
        s.setCreatedAt(now);
        s.setUpdatedAt(now);
        schedules.insert(s);
        BackfillScheduleDTO out = targetOf(s, true);
        for (PlanExercise src : srcItems) {
            PlanExercise e = new PlanExercise();
            e.setItemId(SnowflakeId.next());
            e.setScheduleId(s.getScheduleId());
            e.setExerciseName(src.getExerciseName());
            e.setMuscleGroup(src.getMuscleGroup());
            e.setSets(src.getSets());
            e.setReps(src.getReps());
            e.setIntensityPct(src.getIntensityPct());
            e.setRestSec(src.getRestSec());
            e.setWarmup(src.getWarmup());
            e.setSubstitute(src.getSubstitute());
            e.setStopCondition(src.getStopCondition());
            e.setExpectedDurationSec(src.getExpectedDurationSec());
            e.setRpeTarget(src.getRpeTarget());
            e.setContraindicationFlag(src.getContraindicationFlag());
            e.setCreatedAt(now);
            e.setUpdatedAt(now);
            exercises.insert(e);
            out.getItemIdMap().put(src.getItemId(), e.getItemId());
        }
        return out;
    }

    @Override
    @Transactional
    public Map<String, Object> copyToRelation(Long planId, Long coachId, Long targetRelationId, String changeSummary) {
        TrainingPlan src = need(planId);
        if (!coachId.equals(src.getCreatedBy())) throw new BizException(ErrorCode.FORBIDDEN_ROLE);
        if (targetRelationId == null) throw new BizException(ErrorCode.PARAM_INVALID, "请选择接收学员");
        checkRelation(targetRelationId, coachId);
        List<DailySchedule> rows = schedules.selectList(Wrappers.<DailySchedule>lambdaQuery()
                .eq(DailySchedule::getPlanId, planId)
                .ge(DailySchedule::getWeekNo, 1)
                .orderByAsc(DailySchedule::getTrainDate));
        if (rows.isEmpty()) throw new BizException(ErrorCode.STATE_CONFLICT, "源版本没有可复制的日课");
        Map<Long, List<PlanExercise>> bySchedule = new LinkedHashMap<>();
        List<Long> ids = new ArrayList<>();
        for (DailySchedule r : rows) ids.add(r.getScheduleId());
        for (PlanExercise e : exercises.selectList(Wrappers.<PlanExercise>lambdaQuery()
                .in(PlanExercise::getScheduleId, ids).orderByAsc(PlanExercise::getItemId))) {
            bySchedule.computeIfAbsent(e.getScheduleId(), k -> new ArrayList<>()).add(e);
        }
        Map<Integer, PlanWeekDTO> byWeek = new LinkedHashMap<>();
        for (DailySchedule r : rows) {
            if (r.getWeekNo() == null || r.getDayNo() == null) continue;
            PlanWeekDTO wk = byWeek.computeIfAbsent(r.getWeekNo(), k -> {
                PlanWeekDTO w = new PlanWeekDTO();
                w.setWeekNo(k);
                w.setTrainingDays(new ArrayList<>());
                w.setItems(new ArrayList<>());
                return w;
            });
            wk.getTrainingDays().add(r.getDayNo());
            for (PlanExercise e : bySchedule.getOrDefault(r.getScheduleId(), List.of())) {
                Map<String, Object> it = new LinkedHashMap<>();
                it.put("dayNo", r.getDayNo());
                it.put("exerciseName", e.getExerciseName());
                it.put("muscleGroup", e.getMuscleGroup());
                it.put("sets", e.getSets());
                it.put("reps", e.getReps());
                it.put("intensityPct", e.getIntensityPct());
                it.put("restSec", e.getRestSec());
                if (e.getWarmup() != null) it.put("warmup", e.getWarmup());
                if (e.getSubstitute() != null) it.put("substitute", e.getSubstitute());
                if (e.getStopCondition() != null) it.put("stopCondition", e.getStopCondition());
                if (e.getExpectedDurationSec() != null) it.put("expectedDurationSec", e.getExpectedDurationSec());
                if (e.getRpeTarget() != null) it.put("rpeTarget", e.getRpeTarget());
                wk.getItems().add(it);
            }
        }
        List<PlanWeekDTO> weeks = new ArrayList<>(byWeek.values());
        // 开局日期默认今天；若第 1 周在「今天及之后」一天训练都排不出来，则顺延到下周一，避免整周被裁空
        LocalDate start = LocalDate.now();
        PlanWeekDTO first = byWeek.get(1);
        int firstSelectable = start.getDayOfWeek().getValue();
        boolean firstHasDay = first != null && first.getTrainingDays() != null
                && first.getTrainingDays().stream().anyMatch(d -> d != null && d >= firstSelectable);
        if (!firstHasDay) start = start.with(java.time.DayOfWeek.MONDAY).plusWeeks(1);

        PlanDraftDTO dto = new PlanDraftDTO();
        dto.setRelationId(targetRelationId);
        dto.setTotalWeeks(src.getTotalWeeks());
        dto.setSplitPattern(src.getSplitPattern());
        dto.setWeeks(weeks);
        dto.setStartDate(start.toString());
        dto.setChangeSummary(changeSummary == null || changeSummary.isBlank()
                ? "复制自模板 v" + src.getVersionNo() : changeSummary.trim());
        Map<String, Object> out = createDraft(coachId, dto);
        out.put("copiedFromVersionNo", src.getVersionNo());
        out.put("startDate", start.toString());
        return out;
    }

    @Override
    @Transactional
    public void revertToConfirmed(Long scheduleId) {
        if (scheduleId == null) return;
        // 条件更新：只有仍为 DONE 的日课才能退回 CONFIRMED；并发撤回/重新打卡导致状态已变时报 40905
        int n = schedules.update(null, Wrappers.<DailySchedule>lambdaUpdate()
                .eq(DailySchedule::getScheduleId, scheduleId)
                .eq(DailySchedule::getScheduleStatus, "DONE")
                .set(DailySchedule::getScheduleStatus, "CONFIRMED")
                .set(DailySchedule::getUpdatedAt, LocalDateTime.now()));
        if (n <= 0) throw new BizException(ErrorCode.STATE_CONFLICT, "日课状态已发生变化，请刷新后重试");
    }

    private List<PlanExercise> exercisesOf(Long scheduleId) {
        return exercises.selectList(Wrappers.<PlanExercise>lambdaQuery()
                .eq(PlanExercise::getScheduleId, scheduleId).orderByAsc(PlanExercise::getItemId));
    }

    private static BackfillScheduleDTO targetOf(DailySchedule s, boolean created) {
        BackfillScheduleDTO d = new BackfillScheduleDTO();
        d.setScheduleId(s.getScheduleId());
        d.setPlanId(s.getPlanId());
        d.setTrainDate(s.getTrainDate() == null ? "" : s.getTrainDate().toString());
        d.setCreated(created);
        return d;
    }

    /**
     * 按「周 × 训练日」展开日课：第 1 周从本周一开始，dayNo 1=周一 … 7=周日。
     * 休息日不建日课；动作明细按 dayNo 归属，未标 dayNo 的动作应用到该周所有训练日。
     * weeks 未列出的周沿用上一周安排（周期化基线），保证「只排一周」也能生成完整周期。
     */
    private int expand(TrainingPlan p, List<PlanWeekDTO> weeks, List<Integer> fallbackDays,
                       List<Map<String, Object>> fallbackItems, LocalDate start, LocalDateTime now) {
        // 第 1 周所在自然周的周一；开局日 start 决定第 1 周哪些天可选（start 之前的天不排课）
        LocalDate monday = start.with(java.time.DayOfWeek.MONDAY);
        int firstSelectable = start.getDayOfWeek().getValue();
        List<Integer> carryDays = fallbackDays;
        List<Map<String, Object>> carryItems = fallbackItems;
        int count = 0;
        for (int w = 1; w <= p.getTotalWeeks(); w++) {
            PlanWeekDTO wk = findWeek(weeks, w);
            List<Integer> days;
            List<Map<String, Object>> items;
            if (wk != null && (wk.getTrainingDays() != null || wk.getItems() != null)) {
                days = resolveDays(wk.getTrainingDays(), null, wk.getItems());
                items = wk.getItems();
            } else {
                days = carryDays;
                items = carryItems;
            }
            if (days == null || days.isEmpty()) { days = resolveDays(null, 3, null); }
            List<Integer> fullDays = days;
            if (w == 1) {
                // 第 1 周开局日前面的星期几固定为不可选（不生成日课），后面周次恢复整周可选
                List<Integer> kept = new ArrayList<>();
                for (Integer d : days) if (d != null && d >= firstSelectable) kept.add(d);
                days = kept;
            }
            carryDays = fullDays;
            carryItems = items;
            for (Integer dayNo : days) {
                DailySchedule s = new DailySchedule();
                s.setScheduleId(SnowflakeId.next());
                s.setPlanId(p.getPlanId());
                s.setTrainDate(monday.plusDays((long) (w - 1) * 7 + (dayNo - 1)));
                s.setWeekNo(w);
                s.setDayNo(dayNo);
                s.setPostponeCnt(0);
                s.setScheduleStatus("PENDING");
                s.setCreatedAt(now);
                s.setUpdatedAt(now);
                schedules.insert(s);
                count++;
                if (items == null) continue;
                for (Map<String, Object> item : items) {
                    Integer id = integer(item.get("dayNo"));
                    if (id != null && !id.equals(dayNo)) continue;
                    PlanExercise e = new PlanExercise();
                    e.setItemId(SnowflakeId.next());
                    e.setScheduleId(s.getScheduleId());
                    String name = str(item.get("exerciseName"));
                    e.setExerciseName(name == null ? DictService.EXERCISE_LIBRARY.get(0) : name);
                    e.setMuscleGroup(str(item.get("muscleGroup")) == null ? "全身" : str(item.get("muscleGroup")));
                    e.setSets(integer(item.get("sets")) == null ? 3 : integer(item.get("sets")));
                    e.setReps(integer(item.get("reps")) == null ? 10 : integer(item.get("reps")));
                    e.setIntensityPct(integer(item.get("intensityPct")) == null ? 70 : integer(item.get("intensityPct")));
                    e.setRestSec(integer(item.get("restSec")) == null ? 90 : integer(item.get("restSec")));
                    // 科学执行字段：全部可选，未填则不写；仅作提示，不构成诊断或许可结论
                    e.setWarmup(blankToNull(str(item.get("warmup"))));
                    e.setSubstitute(blankToNull(str(item.get("substitute"))));
                    e.setStopCondition(blankToNull(str(item.get("stopCondition"))));
                    Integer duration = integer(item.get("expectedDurationSec"));
                    e.setExpectedDurationSec(duration == null || duration < 0 ? null : duration);
                    e.setRpeTarget(decimal(item.get("rpeTarget")));
                    e.setContraindicationFlag(0);   // 健康限制仅作降强度提示，不构成诊断结论
                    e.setCreatedAt(now);
                    e.setUpdatedAt(now);
                    exercises.insert(e);
                }
            }
        }
        return count;
    }

    private static PlanWeekDTO findWeek(List<PlanWeekDTO> weeks, int weekNo) {
        if (weeks == null) return null;
        for (PlanWeekDTO w : weeks) if (w != null && w.getWeekNo() != null && w.getWeekNo() == weekNo) return w;
        return null;
    }

    /** 第 1 周的训练日（用于展示「每周 N 天」），没有按周数据时回退到默认集合。 */
    private List<Integer> firstWeekDays(List<PlanWeekDTO> weeks, List<Integer> fallback) {
        PlanWeekDTO first = findWeek(weeks, 1);
        if (first != null && (first.getTrainingDays() != null || first.getItems() != null)) {
            List<Integer> d = resolveDays(first.getTrainingDays(), null, first.getItems());
            if (!d.isEmpty()) return d;
        }
        return fallback;
    }

    /** 训练日来源：显式集合 → 动作明细里的 dayNo → 按每周天数从周一顺排。 */
    private List<Integer> resolveDays(List<Integer> trainingDays, Integer weeklyDays, List<Map<String, Object>> items) {
        TreeSet<Integer> set = new TreeSet<>();
        if (trainingDays != null) {
            for (Integer d : trainingDays) if (d != null && d >= 1 && d <= 7) set.add(d);
        }
        if (set.isEmpty() && items != null) {
            for (Map<String, Object> it : items) {
                Integer d = integer(it.get("dayNo"));
                if (d != null && d >= 1 && d <= 7) set.add(d);
            }
        }
        if (set.isEmpty()) {
            int n = weeklyDays == null ? 3 : weeklyDays;
            n = Math.max(1, Math.min(n, 7));
            for (int i = 1; i <= n; i++) set.add(i);
        }
        return new ArrayList<>(set);
    }

    /** 沿用某个版本已经排好的训练日（按日课反推）。 */
    private List<Integer> daysOf(Long planId, Integer weeklyDays) {
        TreeSet<Integer> set = new TreeSet<>();
        if (planId != null) {
            for (DailySchedule s : schedules.selectList(Wrappers.<DailySchedule>lambdaQuery()
                    .eq(DailySchedule::getPlanId, planId))) {
                if (s.getDayNo() != null && s.getDayNo() >= 1 && s.getDayNo() <= 7) set.add(s.getDayNo());
            }
        }
        if (set.isEmpty()) return resolveDays(null, weeklyDays, null);
        return new ArrayList<>(set);
    }

    /** 解析开局日期：缺省取 fallback（没有则今天）；早于今天且非原值一律拒绝。 */
    private LocalDate resolveStart(String raw, LocalDate fallback) {
        LocalDate today = LocalDate.now();
        if (raw == null || raw.isBlank()) {
            return fallback == null ? today : fallback;
        }
        LocalDate parsed;
        try {
            parsed = LocalDate.parse(raw.trim());
        } catch (RuntimeException e) {
            throw new BizException(ErrorCode.PARAM_INVALID, "开始日期格式应为 yyyy-MM-dd");
        }
        if (parsed.isBefore(today) && !parsed.equals(fallback)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "开始日期不能早于今天（" + today + "）");
        }
        return parsed;
    }

    /** 第 1 周只保留开局日当天及之后的训练日；一天都不剩时直接拒绝，而不是悄悄生成空周。 */
    private List<Integer> requireStartDays(List<Integer> days, LocalDate start) {
        int first = start.getDayOfWeek().getValue();
        List<Integer> kept = new ArrayList<>();
        if (days != null) {
            for (Integer d : days) if (d != null && d >= first) kept.add(d);
        }
        if (kept.isEmpty()) {
            throw new BizException(ErrorCode.PARAM_INVALID,
                    "第 1 周从 " + start + " 开始，开始日之前的星期几不可排课，请至少安排 1 个开始日当天或之后的训练日");
        }
        return kept;
    }

    /**
     * 关节禁忌软拦截：按学员画像的严重关节标记（INJURY / POST_OP）扫描计划里的动作名，
     * 给出可操作的替换提示，不阻断派课（最终由教练结合动作质量判断）。
     */
    private List<String> jointWarnings(Long relationId, List<Map<String, Object>> items) {
        List<String> out = new ArrayList<>();
        if (profiles == null || relationId == null || items == null || items.isEmpty()) return out;
        RelationView r = relations.findById(relationId);
        if (r == null) return out;
        ProfileDTO p = profiles.coachView(r.getStudentId());
        if (p == null || p.getJointFlags() == null || p.getJointFlags().isEmpty()) return out;
        java.util.Set<String> names = new java.util.LinkedHashSet<>();
        for (Map<String, Object> item : items) {
            String n = str(item == null ? null : item.get("exerciseName"));
            if (n != null && !n.isBlank()) names.add(n);
        }
        if (names.isEmpty()) return out;
        for (Map.Entry<String, String> e : p.getJointFlags().entrySet()) {
            boolean severe = "INJURY".equals(e.getValue()) || "POST_OP".equals(e.getValue());
            if (!severe) continue;
            String part = switch (e.getKey()) {
                case "KNEE" -> "膝";
                case "LOW_BACK" -> "腰／下背";
                case "SHOULDER" -> "肩";
                case "HIP" -> "髋";
                case "ANKLE" -> "踝";
                case "ELBOW", "WRIST" -> "肘／腕";
                default -> "";
            };
            if (part.isEmpty()) continue;
            List<String> keywords = switch (e.getKey()) {
                case "KNEE" -> List.of("跳", "深蹲", "弓步", "开合跳", "高抬腿", "冲刺", "腿举");
                case "LOW_BACK" -> List.of("硬拉", "早安式", "体前屈", "杠铃划船", "深蹲", "负重");
                case "SHOULDER" -> List.of("过头", "颈后", "卧推", "推举", "双杠", "引体");
                case "HIP", "ANKLE" -> List.of("深蹲", "弓步", "跳", "变向");
                default -> List.of("弯举", "卧推", "推举");
            };
            List<String> hit = new ArrayList<>();
            for (String name : names) for (String k : keywords) {
                if (name.contains(k)) { hit.add(name); break; }
            }
            if (!hit.isEmpty()) out.add("学员「" + part + "」有诊断或术后标记，计划含高负荷动作："
                    + String.join("、", hit) + "；建议降幅度或按画像提示替换动作，再确认派发");
        }
        return out;
    }

    private void checkRelation(Long relationId, Long coachId) {
        RelationView r = relations.findById(relationId);
        if (r == null || !coachId.equals(r.getCoachId())
                || !("RS_04".equals(r.getRelationStatus()) || "RS_06".equals(r.getRelationStatus()))) {
            throw new BizException(ErrorCode.RELATION_INVALID);
        }
    }

    private TrainingPlan need(Long planId) {
        TrainingPlan p = planId == null ? null : plans.selectById(planId);
        if (p == null) throw new BizException(ErrorCode.PARAM_INVALID, "计划不存在");
        return p;
    }

    private int nextVersion(Long relationId) {
        List<TrainingPlan> rows = plans.selectList(Wrappers.<TrainingPlan>lambdaQuery()
                .eq(TrainingPlan::getRelationId, relationId));
        return rows.stream().map(TrainingPlan::getVersionNo).filter(java.util.Objects::nonNull)
                .mapToInt(Integer::intValue).max().orElse(0) + 1;
    }

    private static String str(Object o) { return o == null ? null : String.valueOf(o); }
    private static String blankToNull(String s) { return s == null || s.trim().isEmpty() ? null : s; }
    private static Integer integer(Object o) {
        if (o == null) return null;
        if (o instanceof Number) return ((Number) o).intValue();
        try { return Integer.valueOf(String.valueOf(o)); } catch (Exception e) { return null; }
    }
    /** 目标 RPE：1-10，越界或非法一律不写（不替教练编造强度）。 */
    private static java.math.BigDecimal decimal(Object o) {
        if (o == null) return null;
        try {
            java.math.BigDecimal v = new java.math.BigDecimal(String.valueOf(o));
            return v.compareTo(java.math.BigDecimal.ONE) >= 0 && v.compareTo(java.math.BigDecimal.TEN) <= 0
                    ? v : null;
        } catch (Exception e) { return null; }
    }
}
