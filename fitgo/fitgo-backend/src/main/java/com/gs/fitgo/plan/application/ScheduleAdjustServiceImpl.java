package com.gs.fitgo.plan.application;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.gs.fitgo.common.api.dto.RelationView;
import com.gs.fitgo.common.api.dto.ScheduleAdjustDTO;
import com.gs.fitgo.common.audit.AuditLogger;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.common.notify.NotifyService;
import com.gs.fitgo.common.port.StudentDirectory;
import com.gs.fitgo.common.util.SnowflakeId;
import com.gs.fitgo.plan.domain.DailySchedule;
import com.gs.fitgo.plan.domain.ScheduleAdjust;
import com.gs.fitgo.plan.domain.TrainingPlan;
import com.gs.fitgo.plan.repository.PlanMapper;
import com.gs.fitgo.plan.repository.ScheduleAdjustMapper;
import com.gs.fitgo.plan.repository.ScheduleMapper;
import com.gs.fitgo.relation.application.RelationQueryService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 调休：学员申请把「某个训练日」调到「某个目标日」（含今天；目标日可以是休息日，也可以已有另一节课）。
 * 教练通过后：目标日是休息日 → 单向迁移，原日变休息日；目标日也有未完成课 → 两日互换。
 * 动作明细绑定 schedule_id，随日课一起移动；统计按 train_date 聚合，自动跟着生效。
 */
@Service
public class ScheduleAdjustServiceImpl implements ScheduleAdjustService {
    private static final int MAX_POSTPONE = 4;
    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final List<String> MOVABLE = List.of("PENDING", "CONFIRMED", "POSTPONED");

    private final ScheduleAdjustMapper adjusts;
    private final ScheduleMapper schedules;
    private final PlanMapper plans;
    private final RelationQueryService relations;
    private final NotifyService notify;
    private final AuditLogger audit;
    private final StudentDirectory students;

    public ScheduleAdjustServiceImpl(ScheduleAdjustMapper adjusts, ScheduleMapper schedules, PlanMapper plans,
                                     RelationQueryService relations, NotifyService notify, AuditLogger audit,
                                     StudentDirectory students) {
        this.adjusts = adjusts;
        this.schedules = schedules;
        this.plans = plans;
        this.relations = relations;
        this.notify = notify;
        this.audit = audit;
        this.students = students;
    }

    @Override
    public Map<String, Object> calendar(Long studentId) {
        RelationView rel = activeRelation(studentId);
        TrainingPlan plan = activePlan(rel.getRelationId());
        List<DailySchedule> rows = planSchedules(plan.getPlanId());
        List<DailySchedule> base = new ArrayList<>();
        for (DailySchedule s : rows) {
            if (s.getWeekNo() != null && s.getWeekNo() > 0) base.add(s);
        }
        if (base.isEmpty()) base = rows;
        List<Map<String, Object>> days = new ArrayList<>();
        for (DailySchedule s : rows) {
            if ("CANCELLED".equals(s.getScheduleStatus()) || s.getTrainDate() == null) continue;
            Map<String, Object> d = new LinkedHashMap<>();
            d.put("date", s.getTrainDate().toString());
            d.put("status", s.getScheduleStatus());
            d.put("weekNo", s.getWeekNo());
            d.put("dayNo", s.getDayNo());
            d.put("postponeCnt", s.getPostponeCnt() == null ? 0 : s.getPostponeCnt());
            days.add(d);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("planVersionNo", plan.getVersionNo());
        out.put("planStart", base.isEmpty() ? "" : base.get(0).getTrainDate().toString());
        out.put("planEnd", base.isEmpty() ? "" : base.get(base.size() - 1).getTrainDate().toString());
        out.put("days", days);
        return out;
    }

    @Override
    @Transactional
    public ScheduleAdjustDTO.View apply(Long studentId, ScheduleAdjustDTO.Apply dto) {
        if (dto == null || dto.getFromDate() == null || dto.getToDate() == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "请选择原训练日和目标训练日");
        }
        LocalDate from = dto.getFromDate();
        LocalDate to = dto.getToDate();
        LocalDate today = LocalDate.now();
        if (from.isBefore(today)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "已过去的日期不可调休");
        }
        if (to.isBefore(today)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "目标训练日不能早于今天；可以把未来训练日提前到今天加练");
        }
        if (from.equals(to)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "原训练日与目标训练日不能是同一天");
        }
        String reason = trim(dto.getReason());
        if (reason.length() > 200) throw new BizException(ErrorCode.PARAM_INVALID, "调休原因最多 200 字");

        RelationView rel = activeRelation(studentId);
        TrainingPlan plan = activePlan(rel.getRelationId());
        List<DailySchedule> planRows = planSchedules(plan.getPlanId());
        checkInPlanWindow(planRows, from);
        checkInPlanWindow(planRows, to);

        DailySchedule fromSchedule = movableOn(planRows, from);
        if (fromSchedule == null) {
            boolean done = planRows.stream().anyMatch(s -> from.equals(s.getTrainDate()) && "DONE".equals(s.getScheduleStatus()));
            throw new BizException(ErrorCode.STATE_CONFLICT,
                    done ? "该日已完成打卡，不能调休" : "原日期没有待执行的训练日课（本身是休息日），无需调走");
        }
        if (fromSchedule.getPostponeCnt() != null && fromSchedule.getPostponeCnt() >= MAX_POSTPONE) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "这节日课调休次数已达上限（" + MAX_POSTPONE + " 次）");
        }
        DailySchedule toSchedule = planRows.stream()
                .filter(s -> to.equals(s.getTrainDate()) && !"CANCELLED".equals(s.getScheduleStatus()))
                .findFirst().orElse(null);
        if (toSchedule != null && "DONE".equals(toSchedule.getScheduleStatus())) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "目标日期已完成打卡，不能覆盖或互换");
        }
        Long pending = adjusts.selectCount(Wrappers.<ScheduleAdjust>lambdaQuery()
                .eq(ScheduleAdjust::getStudentId, studentId)
                .eq(ScheduleAdjust::getStatus, "PENDING"));
        if (pending != null && pending > 0) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "已有一条待审批的调休申请，请等待教练处理或先撤回");
        }

        LocalDateTime now = LocalDateTime.now();
        ScheduleAdjust a = new ScheduleAdjust();
        a.setAdjustId(SnowflakeId.next());
        a.setRelationId(rel.getRelationId());
        a.setStudentId(studentId);
        a.setCoachId(rel.getCoachId());
        a.setFromDate(from);
        a.setToDate(to);
        a.setReason(reason);
        a.setStatus("PENDING");
        a.setCreatedAt(now);
        a.setUpdatedAt(now);
        adjusts.insert(a);

        String mode = toSchedule == null ? "调到休息日" : "与当日课程互换";
        String urgent = today.equals(from) ? "【当天临时请假】" : today.equals(to) ? "【今天加练·休息日改训练日】" : "";
        notify.pushTo(rel.getCoachId(), "SCHEDULE_ADJUST",
                urgent + "学员申请调休：" + from + " → " + to + "（" + mode + "），请到「调休审批」处理");
        audit.log(studentId, "STUDENT", "SCHEDULE_ADJUST_APPLY", "SCHEDULE_ADJUST", a.getAdjustId(),
                null, from + "->" + to + " reason=" + reason);
        return view(a, null);
    }

    @Override
    @Transactional
    public ScheduleAdjustDTO.View review(Long adjustId, Long coachId, ScheduleAdjustDTO.Review dto) {
        if (dto == null || dto.getApprove() == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "请选择通过或拒绝");
        }
        ScheduleAdjust a = adjustId == null ? null : adjusts.selectById(adjustId);
        if (a == null) throw new BizException(ErrorCode.PARAM_INVALID, "调休申请不存在");
        if (!coachId.equals(a.getCoachId())) {
            throw new BizException(ErrorCode.FORBIDDEN_ROLE, "这不是你的学员的调休申请");
        }
        if (!"PENDING".equals(a.getStatus())) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "该申请已处理，不能重复审批");
        }
        RelationView rel = relations.findById(a.getRelationId());
        if (rel == null || !"RS_04".equals(rel.getRelationStatus()) && !"RS_06".equals(rel.getRelationStatus())) {
            throw new BizException(ErrorCode.RELATION_INVALID, "指导关系已结束，无法审批调休");
        }
        LocalDateTime now = LocalDateTime.now();
        String rejectReason = trim(dto.getReason());
        if (rejectReason.length() > 200) throw new BizException(ErrorCode.PARAM_INVALID, "审批说明最多 200 字");

        if (!dto.getApprove()) {
            a.setStatus("REJECTED");
            a.setRejectReason(rejectReason.isEmpty() ? "教练未通过本次调休" : rejectReason);
            a.setHandledAt(now);
            a.setUpdatedAt(now);
            adjusts.updateById(a);
            notify.pushTo(a.getStudentId(), "SCHEDULE_ADJUST",
                    "调休申请未通过：" + a.getFromDate() + " → " + a.getToDate() + "，" + a.getRejectReason());
            audit.log(coachId, "COACH", "SCHEDULE_ADJUST_REJECT", "SCHEDULE_ADJUST", a.getAdjustId(),
                    null, a.getStatus() + " " + a.getRejectReason());
            return view(a, nameOf(a.getStudentId()));
        }

        // 审批时重新校验（申请提交后可能已经打卡或跨天）
        LocalDate today = LocalDate.now();
        if (a.getFromDate().isBefore(today)) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "原日期已过期，请重新申请调休");
        }
        if (a.getToDate().isBefore(today)) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "目标日期已过期，请重新申请调休");
        }
        TrainingPlan plan = activePlan(a.getRelationId());
        List<DailySchedule> planRows = planSchedules(plan.getPlanId());
        DailySchedule fromSchedule = movableOn(planRows, a.getFromDate());
        if (fromSchedule == null) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "原日期的日课已完成或已被调整，无法执行本次调休");
        }
        DailySchedule toSchedule = planRows.stream()
                .filter(s -> a.getToDate().equals(s.getTrainDate()) && !"CANCELLED".equals(s.getScheduleStatus()))
                .findFirst().orElse(null);
        if (toSchedule != null && "DONE".equals(toSchedule.getScheduleStatus())) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "目标日期已有完成的打卡，不能覆盖");
        }
        String before = fromSchedule.getTrainDate() + (toSchedule == null ? "" : " <-> " + toSchedule.getTrainDate());
        String mode;
        if (toSchedule == null) {
            fromSchedule.setTrainDate(a.getToDate());
            bumpPostpone(fromSchedule, now);
            schedules.updateById(fromSchedule);
            mode = "单向改期";
        } else {
            fromSchedule.setTrainDate(a.getToDate());
            toSchedule.setTrainDate(a.getFromDate());
            bumpPostpone(fromSchedule, now);
            bumpPostpone(toSchedule, now);
            schedules.updateById(fromSchedule);
            schedules.updateById(toSchedule);
            mode = "两日互换";
        }
        a.setStatus("APPROVED");
        a.setHandledAt(now);
        a.setUpdatedAt(now);
        adjusts.updateById(a);
        String text = "调休已通过（" + mode + "）：" + a.getFromDate() + " → " + a.getToDate()
                + (rejectReason.isEmpty() ? "" : "，教练备注：" + rejectReason);
        notify.pushTo(a.getStudentId(), "SCHEDULE_ADJUST", text);
        notify.pushTo(a.getCoachId(), "SCHEDULE_ADJUST", "已为学员处理调休：" + a.getFromDate() + " → " + a.getToDate());
        audit.log(coachId, "COACH", "SCHEDULE_ADJUST_APPROVE", "SCHEDULE_ADJUST", a.getAdjustId(),
                before, a.getFromDate() + "->" + a.getToDate() + " " + mode);
        return view(a, nameOf(a.getStudentId()));
    }

    @Override
    @Transactional
    public void cancel(Long adjustId, Long studentId) {
        ScheduleAdjust a = adjustId == null ? null : adjusts.selectById(adjustId);
        if (a == null) throw new BizException(ErrorCode.PARAM_INVALID, "调休申请不存在");
        if (!studentId.equals(a.getStudentId())) throw new BizException(ErrorCode.FORBIDDEN_ROLE, "只能撤回自己的申请");
        if (!"PENDING".equals(a.getStatus())) throw new BizException(ErrorCode.STATE_CONFLICT, "只有待审批的申请可以撤回");
        LocalDateTime now = LocalDateTime.now();
        a.setStatus("CANCELLED");
        a.setHandledAt(now);
        a.setUpdatedAt(now);
        adjusts.updateById(a);
        notify.pushTo(a.getCoachId(), "SCHEDULE_ADJUST", "学员撤回了调休申请：" + a.getFromDate() + " → " + a.getToDate());
        audit.log(studentId, "STUDENT", "SCHEDULE_ADJUST_CANCEL", "SCHEDULE_ADJUST", a.getAdjustId(),
                null, a.getFromDate() + "->" + a.getToDate());
    }

    @Override
    public List<ScheduleAdjustDTO.View> listForStudent(Long studentId) {
        List<ScheduleAdjust> rows = adjusts.selectList(Wrappers.<ScheduleAdjust>lambdaQuery()
                .eq(ScheduleAdjust::getStudentId, studentId)
                .orderByDesc(ScheduleAdjust::getCreatedAt));
        return views(rows);
    }

    @Override
    public List<ScheduleAdjustDTO.View> listForCoach(Long coachId) {
        List<ScheduleAdjust> rows = adjusts.selectList(Wrappers.<ScheduleAdjust>lambdaQuery()
                .eq(ScheduleAdjust::getCoachId, coachId)
                .orderByDesc(ScheduleAdjust::getCreatedAt));
        Map<Long, String> names = new HashMap<>();
        for (ScheduleAdjust a : rows) {
            String n = nameOf(a.getStudentId());
            if (n != null) names.put(a.getStudentId(), n);
        }
        return views(rows, names);
    }

    /** 教练端展示用：直接取学员昵称/姓名，拿不到时返回 null，前端回退为「学员」而不是长串编号。 */
    private String nameOf(Long studentId) {
        if (studentId == null) return null;
        String n = students.displayName(studentId);
        return n == null || n.isBlank() ? null : n.trim();
    }

    private List<ScheduleAdjustDTO.View> views(List<ScheduleAdjust> rows) {
        return views(rows, Map.of());
    }

    private List<ScheduleAdjustDTO.View> views(List<ScheduleAdjust> rows, Map<Long, String> names) {
        List<ScheduleAdjustDTO.View> out = new ArrayList<>();
        for (ScheduleAdjust a : rows) out.add(view(a, names.get(a.getStudentId())));
        return out;
    }

    private ScheduleAdjustDTO.View view(ScheduleAdjust a, String studentName) {
        ScheduleAdjustDTO.View v = new ScheduleAdjustDTO.View();
        v.setAdjustId(a.getAdjustId());
        v.setRelationId(a.getRelationId());
        v.setStudentId(a.getStudentId());
        v.setStudentName(studentName);
        v.setCoachId(a.getCoachId());
        v.setFromDate(a.getFromDate() == null ? "" : a.getFromDate().toString());
        v.setToDate(a.getToDate() == null ? "" : a.getToDate().toString());
        v.setReason(a.getReason());
        v.setStatus(a.getStatus());
        v.setRejectReason(a.getRejectReason());
        v.setCreatedAt(a.getCreatedAt() == null ? "" : a.getCreatedAt().format(DT));
        v.setHandledAt(a.getHandledAt() == null ? "" : a.getHandledAt().format(DT));
        return v;
    }

    private void bumpPostpone(DailySchedule s, LocalDateTime now) {
        s.setPostponeCnt((s.getPostponeCnt() == null ? 0 : s.getPostponeCnt()) + 1);
        if ("CONFIRMED".equals(s.getScheduleStatus())) s.setScheduleStatus("POSTPONED");
        s.setUpdatedAt(now);
    }

    private RelationView activeRelation(Long studentId) {
        RelationView rel = relations.listByStudent(studentId).stream()
                .filter(r -> "RS_04".equals(r.getRelationStatus()) || "RS_06".equals(r.getRelationStatus()))
                .findFirst().orElse(null);
        if (rel == null) throw new BizException(ErrorCode.RELATION_INVALID, "没有服务中的指导关系，无法申请调休");
        return rel;
    }

    private TrainingPlan activePlan(Long relationId) {
        TrainingPlan p = plans.selectOne(Wrappers.<TrainingPlan>lambdaQuery()
                .eq(TrainingPlan::getRelationId, relationId)
                .eq(TrainingPlan::getStatus, "DISPATCHED")
                .orderByDesc(TrainingPlan::getVersionNo).last("LIMIT 1"));
        if (p == null) throw new BizException(ErrorCode.STATE_CONFLICT, "当前没有已派发的训练计划，无法调休");
        return p;
    }

    private List<DailySchedule> planSchedules(Long planId) {
        return schedules.selectList(Wrappers.<DailySchedule>lambdaQuery()
                .eq(DailySchedule::getPlanId, planId)
                .orderByAsc(DailySchedule::getTrainDate));
    }

    private void checkInPlanWindow(List<DailySchedule> rows, LocalDate date) {
        List<DailySchedule> base = new ArrayList<>();
        for (DailySchedule s : rows) {
            if (s.getWeekNo() != null && s.getWeekNo() > 0) base.add(s);
        }
        if (base.isEmpty()) base = rows;
        if (base.isEmpty()) throw new BizException(ErrorCode.STATE_CONFLICT, "当前计划没有日课，无法调休");
        LocalDate first = base.get(0).getTrainDate();
        LocalDate last = base.get(base.size() - 1).getTrainDate();
        if (date.isBefore(first) || date.isAfter(last)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "日期须在当前计划周期（" + first + " 至 " + last + "）内");
        }
    }

    private DailySchedule movableOn(List<DailySchedule> rows, LocalDate date) {
        return rows.stream()
                .filter(s -> date.equals(s.getTrainDate()) && MOVABLE.contains(s.getScheduleStatus()))
                .findFirst().orElse(null);
    }

    private static String trim(String s) { return s == null ? "" : s.trim(); }
}
