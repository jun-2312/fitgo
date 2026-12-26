package com.gs.fitgo.checkin.application;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.gs.fitgo.checkin.domain.CheckinDomainRules;
import com.gs.fitgo.checkin.domain.CheckinSummary;
import com.gs.fitgo.checkin.domain.SetRecord;
import com.gs.fitgo.checkin.domain.TrainingSession;
import com.gs.fitgo.checkin.repository.CheckinMapper;
import com.gs.fitgo.checkin.repository.SessionMapper;
import com.gs.fitgo.checkin.repository.SummaryMapper;
import com.gs.fitgo.common.api.dto.BackfillScheduleDTO;
import com.gs.fitgo.common.api.dto.CheckinBackfillDTO;
import com.gs.fitgo.common.api.dto.CheckinSetDTO;
import com.gs.fitgo.common.api.dto.CheckinSubmitDTO;
import com.gs.fitgo.common.api.dto.PhotoCredentialDTO;
import com.gs.fitgo.common.api.dto.PauseIntervalView;
import com.gs.fitgo.common.api.dto.PlanVersionDTO;
import com.gs.fitgo.common.api.dto.ScheduleView;
import com.gs.fitgo.common.audit.AuditLogger;
import com.gs.fitgo.common.event.CheckinSubmittedEvent;
import com.gs.fitgo.common.event.DomainEventPublisher;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.common.idempotency.IdempotencyGuard;
import com.gs.fitgo.common.photo.PhotoService;
import com.gs.fitgo.common.util.PauseCalendar;
import com.gs.fitgo.common.util.SnowflakeId;
import com.gs.fitgo.plan.application.PlanCommandService;
import com.gs.fitgo.plan.application.PlanQueryService;
import com.gs.fitgo.relation.application.RelationQueryService;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** FR-09 / FT-10：Redis SETNX + uq_set_idempotency 双重幂等；Epley 1RM、容量、执行率与 ≤5 s 同步。 */
@Service
public class CheckinCommandServiceImpl implements CheckinCommandService {
    /** 补交日历窗口：上月 1 日至今天（本月未到的日期与更早月份不允许补交）。 */
    private final CheckinMapper sets;
    private final SessionMapper sessions;
    private final SummaryMapper summaries;
    private final PlanQueryService plans;
    private final PlanCommandService planCommands;
    private final IdempotencyGuard idem;
    private final DomainEventPublisher events;
    private final PhotoService photos;
    private final AuditLogger audit;
    /** 暂停区间只读查询（用于连续打卡跳过暂停期）；单测不注入时等价于无暂停。 */
    private RelationQueryService relations;

    private static final String SESSION_CONFLICT = "该日课的打卡记录已被其他操作更新，请刷新后重试";

    public CheckinCommandServiceImpl(CheckinMapper sets, SessionMapper sessions, SummaryMapper summaries,
                                     PlanQueryService plans, PlanCommandService planCommands,
                                     IdempotencyGuard idem,
                                     DomainEventPublisher events, PhotoService photos,
                                     AuditLogger audit) {
        this.sets = sets;
        this.sessions = sessions;
        this.summaries = summaries;
        this.plans = plans;
        this.planCommands = planCommands;
        this.idem = idem;
        this.events = events;
        this.photos = photos;
        this.audit = audit;
    }

    /** 可选注入：注入后可跳过暂停期计算连续天数；手工构造的单测不注入也不影响原有口径。 */
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    public void setRelations(RelationQueryService relations) {
        this.relations = relations;
    }

    @Override
    @Transactional
    public Map<String, Object> submit(Long studentId, CheckinSubmitDTO dto) {
        if (dto == null || dto.getScheduleId() == null || dto.getSets() == null || dto.getSets().isEmpty()
                || dto.getIdempotencyKey() == null || dto.getIdempotencyKey().isBlank()) {
            throw new BizException(ErrorCode.PARAM_INVALID);
        }
        validateDuration(dto.getDurationMin());
        // 幂等：首次占位执行；重复键若首次已成功则原样回放（replayed=true），仍在处理中则报 40905 待重试
        IdempotencyGuard.Replay replay = idem.begin(dto.getIdempotencyKey());
        if (replay != null) return replay.body();
        try {
            ScheduleView sched = plans.findSchedule(dto.getScheduleId());
            if (sched == null) throw new BizException(ErrorCode.PARAM_INVALID, "日课不存在");
            // 别人的日课不能打卡；未确认接收的计划也不能打卡（否则「确认接收」没有约束力）
            Long owner = plans.scheduleOwner(dto.getScheduleId());
            if (owner != null && !owner.equals(studentId)) {
                throw new BizException(ErrorCode.FORBIDDEN_ROLE, "这节课不属于你");
            }
            // 正常打卡只允许当天及以前的日课；未来日课不能提前完成，否则统计会写进今天、日课被提前置为 DONE。
            LocalDate trainDate;
            try {
                trainDate = LocalDate.parse(sched.getTrainDate());
            } catch (RuntimeException badDate) {
                throw new BizException(ErrorCode.PARAM_INVALID, "日课日期不合法");
            }
            if (trainDate.isAfter(LocalDate.now())) {
                throw new BizException(ErrorCode.STATE_CONFLICT, "还不能提前打卡未来的日课");
            }
            // 正常打卡只认「今天」：往日日课只能走补交接口（有上月 1 日起的窗口与审计留痕），
            // 否则学员拿着历史 scheduleId 就能绕过补交窗口随意回填。
            if (trainDate.isBefore(LocalDate.now())) {
                throw new BizException(ErrorCode.STATE_CONFLICT, "只能对今天的日课打卡；往日训练请走「补交打卡」");
            }
            if ("PENDING".equals(sched.getScheduleStatus())) {
                throw new BizException(ErrorCode.STATE_CONFLICT,
                        "请先在「今日任务」确认接收这份计划，再开始打卡");
            }
            // 一节课多个动作：先拿到「动作 → 计划组数」，用于校验归属，并把组号理解成「该动作内的第几组」
            Map<Long, Integer> plannedByExercise = plans.exerciseSets(dto.getScheduleId());
            if (dto.getSets().size() > 60) {
                throw new BizException(ErrorCode.PARAM_INVALID, "单次提交最多 60 组");
            }
            for (CheckinSetDTO x : dto.getSets()) {
                validate(x);
                if (x.getPlanExerciseId() != null && !plannedByExercise.isEmpty()
                        && !plannedByExercise.containsKey(x.getPlanExerciseId())) {
                    throw new BizException(ErrorCode.PARAM_INVALID, "提交的动作不属于这节课");
                }
            }
            LocalDateTime now = LocalDateTime.now();
            TrainingSession session = sessions.selectOne(Wrappers.<TrainingSession>lambdaQuery()
                    .eq(TrainingSession::getScheduleId, dto.getScheduleId()));
            if (session == null) {
                PlanVersionDTO pv = plans.findPlan(sched.getPlanId());
                session = new TrainingSession();
                session.setSessionId(SnowflakeId.next());
                session.setScheduleId(dto.getScheduleId());
                session.setStudentId(studentId);
                session.setPlanVersionNo(pv == null || pv.getVersionNo() == null ? 1 : pv.getVersionNo());
                session.setStartTime(now);
                session.setTotalVolumeKg(BigDecimal.ZERO);
                session.setSessionStatus("IN_PROGRESS");
                session.setVersion(0);
                session.setCreatedAt(now);
                session.setUpdatedAt(now);
                try {
                    sessions.insert(session);
                } catch (DuplicateKeyException race) {
                    // 同一日课并发提交：唯一索引 uq_session_schedule 拦住第二个会话
                    throw new BizException(ErrorCode.STATE_CONFLICT, "该日课正在提交中，请稍后重试");
                }
            }
            List<Long> ids = new ArrayList<>();
            for (CheckinSetDTO x : dto.getSets()) {
                ids.add(upsert(session, studentId, dto.getIdempotencyKey(), x, now));
            }
            // 覆盖写之后必须从库里重算容量：按增量累加会在重复提交时越盖越大
            BigDecimal total = BigDecimal.ZERO;
            for (SetRecord r : sets.selectList(Wrappers.<SetRecord>lambdaQuery()
                    .eq(SetRecord::getSessionId, session.getSessionId()))) {
                total = total.add(CheckinDomainRules.volume(r.getWeightKg(), r.getReps()));
            }
            casFinishSession(session, total.setScale(1, RoundingMode.HALF_UP), now, dto.getDurationMin(), now);

            planCommands.markCheckedIn(dto.getScheduleId());   // 日课置为已完成，不再是「待确认」
            // 一天多次打卡：按当天全部会话重算汇总，不能只按本次会话覆盖
            BigDecimal rate = recalcSummaryForDay(studentId, trainDate, now);
            events.publish(new CheckinSubmittedEvent(session.getSessionId(), studentId));

            Map<String, Object> out = new LinkedHashMap<>();
            out.put("sessionId", session.getSessionId());
            out.put("recordIds", ids);
            out.put("volumeKg", session.getTotalVolumeKg());
            out.put("executionRate", rate);
            out.put("plannedSets", plans.plannedSetsOnDate(studentId, trainDate));
            out.put("replayed", false);
            idem.complete(dto.getIdempotencyKey(), out);   // 失败才释放；成功把首次结果留作重放
            return out;
        } catch (RuntimeException e) {
            idem.release(dto.getIdempotencyKey());   // 失败释放，避免幂等键卡死
            throw e;
        }
    }

    /**
     * 补交历史打卡：支持「上月 1 日至今天」内任意一天，不再要求教练已提前派发到该天。
     * 1) 校验日期区间（未来拒绝、早于上月 1 日拒绝）；
     * 2) 由 M-04 定位目标日课：已有日课直接复用，没有就克隆模板生成补录日课（weekNo=0，不进计划编制视图）；
     * 3) 请求里的动作 itemId 按映射换到目标日课，再复用逐组 upsert；
     * 4) 汇总与连续天数按该日期重算，并写 BACKFILL_CHECKIN 审计。
     */
    @Override
    @Transactional
    public Map<String, Object> backfill(Long operatorId, String operatorRole, Long studentId, CheckinBackfillDTO dto) {
        if (dto == null || dto.getTrainDate() == null || dto.getTrainDate().isBlank()
                || dto.getSets() == null || dto.getSets().isEmpty()
                || dto.getIdempotencyKey() == null || dto.getIdempotencyKey().isBlank()) {
            throw new BizException(ErrorCode.PARAM_INVALID);
        }
        if (studentId == null) throw new BizException(ErrorCode.PARAM_INVALID, "缺少学员");
        validateDuration(dto.getDurationMin());
        LocalDate trainDate;
        try {
            trainDate = LocalDate.parse(dto.getTrainDate().trim());
        } catch (RuntimeException e) {
            throw new BizException(ErrorCode.PARAM_INVALID, "补交日期格式应为 yyyy-MM-dd");
        }
        LocalDate today = LocalDate.now();
        if (trainDate.isAfter(today)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "只能补交今天及以前日期的训练打卡");
        }
        if (trainDate.isBefore(today.withDayOfMonth(1).minusMonths(1))) {
            throw new BizException(ErrorCode.PARAM_INVALID, "仅支持补交上月及本月（" + today.withDayOfMonth(1).minusMonths(1) + " 至 " + today + "）内的训练打卡");
        }
        // 幂等回放与正常打卡一致：补交成功后的重复键直接返回首次结果
        IdempotencyGuard.Replay replay = idem.begin(dto.getIdempotencyKey());
        if (replay != null) return replay.body();
        try {
            BackfillScheduleDTO target = planCommands.ensureBackfillSchedule(
                    studentId, trainDate, dto.getTemplateScheduleId());
            Long scheduleId = target.getScheduleId();
            Long owner = plans.scheduleOwner(scheduleId);
            if (owner != null && !owner.equals(studentId)) {
                throw new BizException(ErrorCode.FORBIDDEN_ROLE, "这节课不属于该学员");
            }
            Map<Long, Integer> plannedByExercise = plans.exerciseSets(scheduleId);
            if (dto.getSets().size() > 60) {
                throw new BizException(ErrorCode.PARAM_INVALID, "单次提交最多 60 组");
            }
            Map<Long, Long> itemMap = target.getItemIdMap() == null ? Map.of() : target.getItemIdMap();
            for (CheckinSetDTO x : dto.getSets()) {
                validate(x);
                Long src = x.getPlanExerciseId();
                if (!plannedByExercise.isEmpty() && src != null) {
                    Long mapped = itemMap.get(src);
                    if (mapped == null) {
                        throw new BizException(ErrorCode.PARAM_INVALID, "提交的动作不属于这节课");
                    }
                    x.setPlanExerciseId(mapped);   // 模板动作 → 目标日课动作
                }
            }
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime base = trainDate.atTime(9, 0);   // 补交记录统一落在当日 09:00 起，按录入顺序递增秒数
            TrainingSession session = sessions.selectOne(Wrappers.<TrainingSession>lambdaQuery()
                    .eq(TrainingSession::getScheduleId, scheduleId));
            if (session == null) {
                PlanVersionDTO pv = plans.findPlan(target.getPlanId());
                session = new TrainingSession();
                session.setSessionId(SnowflakeId.next());
                session.setScheduleId(scheduleId);
                session.setStudentId(studentId);
                session.setPlanVersionNo(pv == null || pv.getVersionNo() == null ? 1 : pv.getVersionNo());
                session.setStartTime(base);
                session.setTotalVolumeKg(BigDecimal.ZERO);
                session.setSessionStatus("IN_PROGRESS");
                session.setVersion(0);
                session.setCreatedAt(now);
                session.setUpdatedAt(now);
                try {
                    sessions.insert(session);
                } catch (DuplicateKeyException race) {
                    throw new BizException(ErrorCode.STATE_CONFLICT, "该日课正在提交中，请稍后重试");
                }
            }
            List<Long> ids = new ArrayList<>();
            int seq = 0;
            for (CheckinSetDTO x : dto.getSets()) {
                ids.add(upsert(session, studentId, dto.getIdempotencyKey(), x, base.plusSeconds(seq++)));
            }
            BigDecimal total = BigDecimal.ZERO;
            for (SetRecord r : sets.selectList(Wrappers.<SetRecord>lambdaQuery()
                    .eq(SetRecord::getSessionId, session.getSessionId()))) {
                total = total.add(CheckinDomainRules.volume(r.getWeightKg(), r.getReps()));
            }
            casFinishSession(session, total.setScale(1, RoundingMode.HALF_UP), base.plusHours(1),
                    dto.getDurationMin(), now);

            planCommands.markCheckedIn(scheduleId);
            BigDecimal rate = recalcSummaryForDay(studentId, trainDate, now);
            recalcStreakFrom(studentId, trainDate, now);   // 补的是中间某天时，后面已存在的连续天数要跟着重算
            audit.log(operatorId, operatorRole, "BACKFILL_CHECKIN", "TRAINING_SESSION",
                    session.getSessionId(), null,
                    trainDate + " executionRate=" + rate
                            + (target.isCreated() ? " newSchedule=" + scheduleId : ""));

            Map<String, Object> out = new LinkedHashMap<>();
            out.put("sessionId", session.getSessionId());
            out.put("recordIds", ids);
            out.put("volumeKg", session.getTotalVolumeKg());
            out.put("executionRate", rate);
            out.put("trainDate", trainDate.toString());
            out.put("studentId", studentId);
            out.put("scheduleId", scheduleId);
            out.put("newSchedule", target.isCreated());
            out.put("replayed", false);
            idem.complete(dto.getIdempotencyKey(), out);
            return out;
        } catch (RuntimeException e) {
            idem.release(dto.getIdempotencyKey());
            throw e;
        }
    }

    /**
     * 会话收尾用版本号 CAS 更新（DONE + 容量 + 结束时间）。
     * 并发提交/撤回同一日课时，只有一方能写入成功，另一方影响行数为 0 直接报 40905，
     * 事务回滚后不会留下「已删记录还被会话引用」或容量被旧值覆盖的中间态。
     */
    private void casFinishSession(TrainingSession session, BigDecimal total, LocalDateTime endTime,
                                  Integer durationMin, LocalDateTime now) {
        int ver = session.getVersion() == null ? 0 : session.getVersion();
        int n = sessions.update(null, Wrappers.<TrainingSession>lambdaUpdate()
                .eq(TrainingSession::getSessionId, session.getSessionId())
                .eq(TrainingSession::getVersion, ver)
                .set(TrainingSession::getTotalVolumeKg, total)
                .set(TrainingSession::getSessionStatus, "DONE")
                .set(endTime != null, TrainingSession::getEndTime, endTime)
                // 实测训练时长可选：没填不覆盖已有值，后续更正提交可以补录
                .set(durationMin != null, TrainingSession::getDurationMin, durationMin)
                .set(TrainingSession::getUpdatedAt, now)
                .set(TrainingSession::getVersion, ver + 1));
        if (n <= 0) throw new BizException(ErrorCode.STATE_CONFLICT, SESSION_CONFLICT);
        session.setTotalVolumeKg(total);
        session.setSessionStatus("DONE");
        if (endTime != null) session.setEndTime(endTime);
        if (durationMin != null) session.setDurationMin(durationMin);
        session.setUpdatedAt(now);
        session.setVersion(ver + 1);
    }

    /**
     * 同一（会话, 动作, 组号）只保留一条：再次提交即覆盖，而不是撞 uq_set_no 抛 500。
     * 这样「改了重量再交一次」与「手抖点两次」都表现为更正，不会重复计数。
     */
    private Long upsert(TrainingSession session, Long studentId, String batchKey,
                        CheckinSetDTO x, LocalDateTime now) {
        SetRecord existing = findSet(session.getSessionId(), x);
        if (existing == null) {
            SetRecord r = new SetRecord();
            r.setRecordId(SnowflakeId.next());
            r.setSessionId(session.getSessionId());
            r.setStudentId(studentId);
            r.setPlanExerciseId(x.getPlanExerciseId());
            r.setSetNo(x.getSetNo());
            r.setWeightKg(x.getWeightKg());
            r.setReps(x.getReps());
            r.setRpe(x.getRpe());
            r.setRestActualSec(x.getRestActualSec());
            r.setDurationSec(x.getDurationSec());
            r.setActualExercise(x.getActualExercise() == null || x.getActualExercise().isBlank() ? null : x.getActualExercise().trim());
            r.setPhotoKey(x.getPhotoKey());
            r.setPhotoPending(x.getPhotoKey() == null ? 1 : 0); // 24 h 内可补传，文字打卡先落库
            r.setOccurredAt(now);
            r.setIdempotencyKey(recordKey(batchKey, x));
            r.setCreatedAt(now);
            r.setUpdatedAt(now);
            try {
                sets.insert(r);
                return r.getRecordId();
            } catch (org.springframework.dao.DuplicateKeyException race) {
                // 并发双提交：对方已写入同一组，改为覆盖，保证请求不失败
                existing = findSet(session.getSessionId(), x);
                if (existing == null) throw race;
            }
        }
        existing.setWeightKg(x.getWeightKg());
        existing.setReps(x.getReps());
        existing.setRpe(x.getRpe());
        if (x.getRestActualSec() != null) existing.setRestActualSec(x.getRestActualSec());
        if (x.getDurationSec() != null) existing.setDurationSec(x.getDurationSec());
        existing.setActualExercise(x.getActualExercise() == null || x.getActualExercise().isBlank() ? null : x.getActualExercise().trim());
        if (x.getPhotoKey() != null) {
            existing.setPhotoKey(x.getPhotoKey());
            existing.setPhotoPending(0);
        }
        existing.setIdempotencyKey(recordKey(batchKey, x));
        existing.setOccurredAt(now);
        existing.setUpdatedAt(now);
        sets.updateById(existing);
        return existing.getRecordId();
    }

    private SetRecord findSet(Long sessionId, CheckinSetDTO x) {
        com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SetRecord> q =
                Wrappers.<SetRecord>lambdaQuery()
                        .eq(SetRecord::getSessionId, sessionId)
                        .eq(SetRecord::getSetNo, x.getSetNo());
        if (x.getPlanExerciseId() == null) q.isNull(SetRecord::getPlanExerciseId);
        else q.eq(SetRecord::getPlanExerciseId, x.getPlanExerciseId());
        return sets.selectOne(q);
    }

    /** 幂等键列 64 位：批量键 36 + 动作 19 + 组号，刚好放得下。 */
    private String recordKey(String batchKey, CheckinSetDTO x) {
        return batchKey + ":" + (x.getPlanExerciseId() == null ? "0" : x.getPlanExerciseId()) + ":" + x.getSetNo();
    }

    @Override
    @Transactional
    public Map<String, Object> removeSet(Long studentId, Long recordId) {
        SetRecord r = recordId == null ? null : sets.selectById(recordId);
        if (r == null || studentId == null || !studentId.equals(r.getStudentId())) {
            throw new BizException(ErrorCode.FORBIDDEN_ROLE, "只能撤回自己的打卡记录");
        }
        TrainingSession session = r.getSessionId() == null ? null : sessions.selectById(r.getSessionId());
        // 条件删除：同一组已被并发撤回时影响行数为 0，直接报冲突而不是重复扣减
        int removed = sets.delete(Wrappers.<SetRecord>lambdaQuery()
                .eq(SetRecord::getRecordId, recordId)
                .eq(SetRecord::getStudentId, studentId));
        if (removed <= 0) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "该组打卡记录已被撤回或更新，请刷新后重试");
        }
        LocalDateTime now = LocalDateTime.now();
        LocalDate day = r.getOccurredAt() == null ? LocalDate.now() : r.getOccurredAt().toLocalDate();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("recordId", recordId);
        if (session != null) {
            int ver = session.getVersion() == null ? 0 : session.getVersion();
            List<SetRecord> remain = sets.selectList(Wrappers.<SetRecord>lambdaQuery()
                    .eq(SetRecord::getSessionId, session.getSessionId()));
            if (remain.isEmpty()) {
                // 这一节只剩这一组：撤回后整节会话作废，日课退回已确认（可重新打卡）
                int gone = sessions.delete(Wrappers.<TrainingSession>lambdaQuery()
                        .eq(TrainingSession::getSessionId, session.getSessionId())
                        .eq(TrainingSession::getVersion, ver));
                if (gone <= 0) throw new BizException(ErrorCode.STATE_CONFLICT, SESSION_CONFLICT);
                if (session.getScheduleId() != null) planCommands.revertToConfirmed(session.getScheduleId());
                out.put("sessionRemoved", true);
            } else {
                BigDecimal total = BigDecimal.ZERO;
                for (SetRecord x : remain) total = total.add(CheckinDomainRules.volume(x.getWeightKg(), x.getReps()));
                BigDecimal rounded = total.setScale(1, RoundingMode.HALF_UP);
                int n = sessions.update(null, Wrappers.<TrainingSession>lambdaUpdate()
                        .eq(TrainingSession::getSessionId, session.getSessionId())
                        .eq(TrainingSession::getVersion, ver)
                        .set(TrainingSession::getTotalVolumeKg, rounded)
                        .set(TrainingSession::getUpdatedAt, now)
                        .set(TrainingSession::getVersion, ver + 1));
                if (n <= 0) throw new BizException(ErrorCode.STATE_CONFLICT, SESSION_CONFLICT);
                session.setTotalVolumeKg(rounded);
                session.setUpdatedAt(now);
                session.setVersion(ver + 1);
            }
        }
        BigDecimal rate = recalcSummaryForDay(studentId, day, now);
        Map<String, Object> agg = sets.dayAggregate(studentId, day.atStartOfDay(), day.plusDays(1).atStartOfDay());
        int done = agg == null || agg.get("doneSets") == null ? 0 : ((Number) agg.get("doneSets")).intValue();
        if (done == 0) {
            // 当天已无任何打卡组：不保留 0 组汇总，避免连续打卡天数额外 +1
            summaries.delete(Wrappers.<CheckinSummary>lambdaQuery()
                    .eq(CheckinSummary::getStudentId, studentId).eq(CheckinSummary::getStatDate, day));
            rate = BigDecimal.ZERO;
        }
        recalcStreakFrom(studentId, day, now);
        audit.log(studentId, "STUDENT", "CHECKIN_DELETE", "SET_RECORD", recordId, "1", "0");
        out.put("executionRate", rate);
        return out;
    }

    @Override
    public PhotoCredentialDTO photoCredential(Long studentId, String photoKey) {
        String key = (photoKey == null || photoKey.isBlank())
                ? "set/" + studentId + "/" + UUID.randomUUID().toString().replace("-", "")
                : photoKey;
        return photos.issueUploadCredential(key);
    }

    /** 一天多次打卡时按当天全部组数/容量与全部已完成日课的计划组数重算汇总，避免后一次覆盖前一次。 */
    private BigDecimal recalcSummaryForDay(Long studentId, LocalDate day, LocalDateTime now) {
        Map<String, Object> agg = sets.dayAggregate(studentId, day.atStartOfDay(), day.plusDays(1).atStartOfDay());
        int done = agg == null || agg.get("doneSets") == null ? 0 : ((Number) agg.get("doneSets")).intValue();
        BigDecimal volume = agg == null || agg.get("volumeKg") == null ? BigDecimal.ZERO
                : new BigDecimal(agg.get("volumeKg").toString()).setScale(1, RoundingMode.HALF_UP);
        int planned = plans.plannedSetsOnDate(studentId, day);
        // 无计划日（休息日自由训练、补交生成的历史日课）不伪造分母，执行率记 0 且 plannedSets=0，
        // 前端按「自由训练」展示，避免 100% 的假象；有效组数/容量与阶段报告同为 RPE ≥ 6 口径。
        BigDecimal rate = planned <= 0 ? BigDecimal.ZERO
                : BigDecimal.valueOf(done * 100L).divide(BigDecimal.valueOf(planned), 1, RoundingMode.HALF_UP)
                  .min(BigDecimal.valueOf(100));

        CheckinSummary s = summaries.selectOne(Wrappers.<CheckinSummary>lambdaQuery()
                .eq(CheckinSummary::getStudentId, studentId).eq(CheckinSummary::getStatDate, day));
        // 连续打卡：暂停期且未训练的日子不算断签，顺延到暂停前最后一个有记录的自然日
        List<PauseIntervalView> pauses = studentPauses(studentId);
        int streak = streakBefore(studentId, day, pauses) + 1;
        boolean fresh = s == null;
        if (fresh) {
            s = new CheckinSummary();
            s.setSummaryId(SnowflakeId.next());
            s.setStudentId(studentId);
            s.setStatDate(day);
            s.setCreatedAt(now);
        }
        s.setPlannedSets(planned);
        s.setDoneSets(done);
        s.setExecutionRate(rate);
        s.setVolumeKg(volume);
        s.setStreakDays(streak);
        s.setSyncedToCoachAt(now);   // 教练端同步 ≤5 s
        s.setUpdatedAt(now);
        if (fresh) {
            try {
                summaries.insert(s);
            } catch (DuplicateKeyException race) {
                // 同一学员同一天并发写汇总（两节日课几乎同时提交）：唯一索引拦住后改为更新已有行
                CheckinSummary exist = summaries.selectOne(Wrappers.<CheckinSummary>lambdaQuery()
                        .eq(CheckinSummary::getStudentId, studentId).eq(CheckinSummary::getStatDate, day));
                if (exist == null) throw race;
                s.setSummaryId(exist.getSummaryId());
                s.setCreatedAt(exist.getCreatedAt());
                summaries.updateById(s);
            }
        } else {
            summaries.updateById(s);
        }
        return rate;
    }

    /** 从 fromDay 起顺延重算连续打卡天数：连续自然日都有汇总时递增；暂停期无记录的日子跳过不中断。 */
    private void recalcStreakFrom(Long studentId, LocalDate fromDay, LocalDateTime now) {
        List<PauseIntervalView> pauses = studentPauses(studentId);
        int prevStreak = streakBefore(studentId, fromDay, pauses);
        LocalDate cursor = fromDay;
        LocalDate today = LocalDate.now();
        while (!cursor.isAfter(today)) {
            CheckinSummary cur = summaries.selectOne(Wrappers.<CheckinSummary>lambdaQuery()
                    .eq(CheckinSummary::getStudentId, studentId)
                    .eq(CheckinSummary::getStatDate, cursor));
            if (cur == null) {
                if (PauseCalendar.coversDay(pauses, cursor)) { cursor = cursor.plusDays(1); continue; }
                break;
            }
            int streak = prevStreak + 1;
            if (!Integer.valueOf(streak).equals(cur.getStreakDays())) {
                cur.setStreakDays(streak);
                cur.setUpdatedAt(now);
                summaries.updateById(cur);
            }
            prevStreak = streak;
            cursor = cursor.plusDays(1);
        }
    }

    /**
     * day 之前最近一个「有效日」的连续天数：暂停期且没有打卡记录的日期直接跳过（不算断签也不算 +1），
     * 遇到第一个非暂停日时——有汇总则取其连续天数，没有汇总则视为断签返回 0。
     */
    private int streakBefore(Long studentId, LocalDate day, List<PauseIntervalView> pauses) {
        LocalDate cursor = day.minusDays(1);
        LocalDate earliest = day.minusDays(366);
        while (!cursor.isBefore(earliest)) {
            CheckinSummary prev = summaries.selectOne(Wrappers.<CheckinSummary>lambdaQuery()
                    .eq(CheckinSummary::getStudentId, studentId)
                    .eq(CheckinSummary::getStatDate, cursor));
            if (prev != null) return prev.getStreakDays() == null ? 0 : prev.getStreakDays();
            if (PauseCalendar.coversDay(pauses, cursor)) { cursor = cursor.minusDays(1); continue; }
            return 0;
        }
        return 0;
    }

    private List<PauseIntervalView> studentPauses(Long studentId) {
        if (relations == null || studentId == null) return List.of();
        List<PauseIntervalView> list = relations.pauseIntervalsOfStudent(studentId);
        return list == null ? List.of() : list;
    }

    private void validate(CheckinSetDTO x) {
        if (x == null || x.getSetNo() == null || x.getWeightKg() == null || x.getReps() == null || x.getRpe() == null) {
            throw new BizException(ErrorCode.PARAM_INVALID);
        }
        if (x.getWeightKg().compareTo(BigDecimal.ZERO) < 0
                || x.getWeightKg().compareTo(BigDecimal.valueOf(500)) > 0
                || x.getReps() < 1 || x.getReps() > 100
                || x.getRpe().compareTo(BigDecimal.ZERO) < 0
                || x.getRpe().compareTo(BigDecimal.TEN) > 0
                || x.getSetNo() < 1 || x.getSetNo() > 30) {
            throw new BizException(ErrorCode.PARAM_INVALID, "组次数据超出允许范围");
        }
        // 实测组间歇与计时动作时长：可选，但填了就要在合理范围内，否则无法用于超量核对
        if ((x.getRestActualSec() != null && (x.getRestActualSec() < 0 || x.getRestActualSec() > 1800))
                || (x.getDurationSec() != null && (x.getDurationSec() < 0 || x.getDurationSec() > 3600))) {
            throw new BizException(ErrorCode.PARAM_INVALID, "组间歇须在 0-1800 秒，计时时长须在 0-3600 秒");
        }
        if (x.getPhotoKey() != null) {
            String bad = PhotoService.validateKeys(x.getPhotoKey());
            if (bad != null) throw new BizException(ErrorCode.PARAM_INVALID, bad);
        }
    }

    /** 训练总时长可选，填了必须是 1-600 分钟（10 小时上限，超出视为录入错误）。 */
    private static void validateDuration(Integer durationMin) {
        if (durationMin != null && (durationMin < 1 || durationMin > 600)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "训练总时长须在 1-600 分钟");
        }
    }
}
