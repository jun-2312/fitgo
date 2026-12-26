package com.gs.fitgo.plan.application;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gs.fitgo.common.api.dto.PlanDraftDTO;
import com.gs.fitgo.common.api.dto.PlanWeekDTO;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.common.util.SnowflakeId;
import com.gs.fitgo.plan.domain.DailySchedule;
import com.gs.fitgo.plan.domain.PlanExercise;
import com.gs.fitgo.plan.domain.PlanTemplate;
import com.gs.fitgo.plan.domain.TrainingPlan;
import com.gs.fitgo.plan.repository.ExerciseMapper;
import com.gs.fitgo.plan.repository.PlanMapper;
import com.gs.fitgo.plan.repository.PlanTemplateMapper;
import com.gs.fitgo.plan.repository.ScheduleMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 教练计划模板库：把常用周计划存为模板，一键套用到新学员。
 * 套用只是生成一份新的草稿计划（自动按周展开、沿用渐进/复制规则），教练仍可检查后再派发。
 */
@Service
public class PlanTemplateService {
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final TypeReference<List<PlanWeekDTO>> WEEKS = new TypeReference<>() {};

    private final PlanTemplateMapper templates;
    private final PlanMapper plans;
    private final ScheduleMapper schedules;
    private final ExerciseMapper exercises;
    private final PlanCommandService commands;
    private final ObjectMapper json;

    public PlanTemplateService(PlanTemplateMapper templates, PlanMapper plans, ScheduleMapper schedules,
                               ExerciseMapper exercises, PlanCommandService commands, ObjectMapper json) {
        this.templates = templates;
        this.plans = plans;
        this.schedules = schedules;
        this.exercises = exercises;
        this.commands = commands;
        this.json = json;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> list(Long coachId) {
        if (coachId == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        List<Map<String, Object>> out = new ArrayList<>();
        for (PlanTemplate t : templates.selectList(Wrappers.<PlanTemplate>lambdaQuery()
                .eq(PlanTemplate::getCoachId, coachId)
                .orderByDesc(PlanTemplate::getUpdatedAt)
                .orderByDesc(PlanTemplate::getTemplateId))) {
            out.add(view(t));
        }
        return out;
    }

    /**
     * 保存模板：来源二选一——
     * 1) planId：把某个已有计划版本按周聚合成快照（教练自己的版本）；
     * 2) weeks：直接保存当前编辑器里的按周安排（即使计划还没落库）。
     */
    @Transactional
    public Map<String, Object> save(Long coachId, Map<String, Object> body) {
        if (coachId == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        if (body == null) throw new BizException(ErrorCode.PARAM_INVALID, "缺少模板内容");
        String name = text(body.get("name"), 60, "模板名称");
        if (name == null) throw new BizException(ErrorCode.PARAM_INVALID, "请填写模板名称");
        String note = text(body.get("note"), 200, "使用说明");

        Integer totalWeeks;
        Integer weeklyDays;
        String splitPattern;
        List<PlanWeekDTO> weeks;

        Long planId = longVal(body.get("planId"));
        if (planId != null) {
            TrainingPlan p = plans.selectById(planId);
            if (p == null) throw new BizException(ErrorCode.PARAM_INVALID, "计划不存在");
            if (!coachId.equals(p.getCreatedBy())) throw new BizException(ErrorCode.FORBIDDEN_ROLE, "只能把自己的计划存为模板");
            weeks = weeksOfPlan(planId);
            if (weeks.isEmpty()) throw new BizException(ErrorCode.STATE_CONFLICT, "该计划还没有可保存的日课");
            totalWeeks = clampWeeks(p.getTotalWeeks() == null ? weeks.size() : p.getTotalWeeks());
            weeklyDays = p.getWeeklyDays() == null ? 3 : p.getWeeklyDays();
            splitPattern = p.getSplitPattern() == null ? "全身分化" : p.getSplitPattern();
        } else {
            weeks = parseWeeks(body.get("weeks"));
            if (weeks.isEmpty()) throw new BizException(ErrorCode.PARAM_INVALID, "请先排好至少一周的训练内容，再保存为模板");
            Integer tw = intVal(body.get("totalWeeks"));
            totalWeeks = clampWeeks(tw == null ? maxWeekNo(weeks) : tw);
            Integer wd = intVal(body.get("weeklyDays"));
            weeklyDays = wd == null ? firstWeekDayCount(weeks) : Math.max(1, Math.min(wd, 7));
            String sp = body.get("splitPattern") == null ? null : String.valueOf(body.get("splitPattern")).trim();
            splitPattern = sp == null || sp.isEmpty() ? "全身分化" : sp;
        }

        LocalDateTime now = LocalDateTime.now();
        PlanTemplate t = new PlanTemplate();
        t.setTemplateId(SnowflakeId.next());
        t.setCoachId(coachId);
        t.setName(name);
        t.setNote(note);
        t.setTotalWeeks(totalWeeks);
        t.setWeeklyDays(weeklyDays);
        t.setSplitPattern(splitPattern);
        try {
            t.setContentJson(json.writeValueAsString(weeks));
        } catch (Exception e) {
            throw new BizException(ErrorCode.PARAM_INVALID, "模板内容无法序列化，请检查每周安排");
        }
        t.setCreatedAt(now);
        t.setUpdatedAt(now);
        templates.insert(t);
        return view(t);
    }

    @Transactional
    public void delete(Long coachId, Long templateId) {
        if (coachId == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        PlanTemplate t = templateId == null ? null : templates.selectById(templateId);
        if (t == null) throw new BizException(ErrorCode.PARAM_INVALID, "模板不存在或已删除");
        if (!coachId.equals(t.getCoachId())) throw new BizException(ErrorCode.FORBIDDEN_ROLE, "只能删除自己的模板");
        templates.deleteById(templateId);
    }

    /**
     * 套用模板到指定学员：生成新的计划草稿版本并按周展开日课（未列出的周沿用上一周，与渐进复制一致）。
     * 开局日期默认今天；若第 1 周的可用训练日全在今天之前，则顺延到下周一，避免第 1 周被裁空。
     */
    @Transactional
    public Map<String, Object> apply(Long coachId, Long templateId, Map<String, Object> body) {
        if (coachId == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        PlanTemplate t = templateId == null ? null : templates.selectById(templateId);
        if (t == null) throw new BizException(ErrorCode.PARAM_INVALID, "模板不存在或已删除");
        if (!coachId.equals(t.getCoachId())) throw new BizException(ErrorCode.FORBIDDEN_ROLE, "只能套用自己的模板");
        if (body == null) throw new BizException(ErrorCode.PARAM_INVALID, "缺少接收学员");
        Long relationId = longVal(body.get("relationId"));
        if (relationId == null) throw new BizException(ErrorCode.PARAM_INVALID, "请选择接收学员");

        List<PlanWeekDTO> weeks;
        try {
            weeks = t.getContentJson() == null ? new ArrayList<>() : json.readValue(t.getContentJson(), WEEKS);
        } catch (Exception e) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "模板内容已损坏，请重新保存模板");
        }
        if (weeks == null || weeks.isEmpty()) throw new BizException(ErrorCode.STATE_CONFLICT, "模板没有可套用的周安排");

        String rawStart = body.get("startDate") == null ? null : String.valueOf(body.get("startDate")).trim();
        LocalDate start = rawStart == null || rawStart.isEmpty() ? defaultStart(weeks) : null;
        String rawSummary = body.get("changeSummary") == null ? null : String.valueOf(body.get("changeSummary")).trim();
        String summary = rawSummary == null || rawSummary.isEmpty() ? "套用模板「" + t.getName() + "」" : rawSummary;

        PlanDraftDTO dto = new PlanDraftDTO();
        dto.setRelationId(relationId);
        dto.setTotalWeeks(t.getTotalWeeks());
        dto.setWeeklyDays(t.getWeeklyDays());
        dto.setSplitPattern(t.getSplitPattern());
        dto.setWeeks(weeks);
        dto.setStartDate(start == null ? rawStart : start.toString());
        dto.setChangeSummary(summary.length() > 255 ? summary.substring(0, 255) : summary);

        Map<String, Object> out = new LinkedHashMap<>(commands.createDraft(coachId, dto));
        out.put("templateId", t.getTemplateId());
        out.put("templateName", t.getName());
        return out;
    }

    /** 把某个计划版本按周聚合成模板快照（week_no >= 1 的常规日课，补录日课不进模板）。 */
    private List<PlanWeekDTO> weeksOfPlan(Long planId) {
        List<DailySchedule> rows = schedules.selectList(Wrappers.<DailySchedule>lambdaQuery()
                .eq(DailySchedule::getPlanId, planId)
                .ge(DailySchedule::getWeekNo, 1)
                .orderByAsc(DailySchedule::getTrainDate));
        if (rows.isEmpty()) return new ArrayList<>();
        List<Long> ids = new ArrayList<>();
        for (DailySchedule r : rows) ids.add(r.getScheduleId());
        Map<Long, List<PlanExercise>> bySchedule = new LinkedHashMap<>();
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
            if (!wk.getTrainingDays().contains(r.getDayNo())) wk.getTrainingDays().add(r.getDayNo());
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
        return new ArrayList<>(byWeek.values());
    }

    private List<PlanWeekDTO> parseWeeks(Object raw) {
        if (raw == null) return new ArrayList<>();
        try {
            List<PlanWeekDTO> list = json.convertValue(raw, WEEKS);
            List<PlanWeekDTO> out = new ArrayList<>();
            if (list != null) {
                for (PlanWeekDTO w : list) {
                    if (w == null || w.getWeekNo() == null) continue;
                    if (w.getWeekNo() < 1 || w.getWeekNo() > 52) {
                        throw new BizException(ErrorCode.PARAM_INVALID, "周次需在 1-52 之间");
                    }
                    if ((w.getTrainingDays() == null || w.getTrainingDays().isEmpty())
                            && (w.getItems() == null || w.getItems().isEmpty())) continue;
                    out.add(w);
                }
            }
            out.sort((a, b) -> Integer.compare(a.getWeekNo(), b.getWeekNo()));
            return out;
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            throw new BizException(ErrorCode.PARAM_INVALID, "模板的周安排格式不正确");
        }
    }

    private static LocalDate defaultStart(List<PlanWeekDTO> weeks) {
        LocalDate start = LocalDate.now();
        PlanWeekDTO first = null;
        for (PlanWeekDTO w : weeks) if (w.getWeekNo() != null && w.getWeekNo() == 1) first = w;
        if (first == null) return start;
        java.util.TreeSet<Integer> days = new java.util.TreeSet<>();
        if (first.getTrainingDays() != null) {
            for (Integer d : first.getTrainingDays()) if (d != null) days.add(d);
        }
        if (days.isEmpty() && first.getItems() != null) {
            for (Map<String, Object> it : first.getItems()) {
                Integer d = intVal(it == null ? null : it.get("dayNo"));
                if (d != null) days.add(d);
            }
        }
        if (days.isEmpty()) return start;
        int firstSelectable = start.getDayOfWeek().getValue();
        boolean hasDay = days.stream().anyMatch(d -> d >= firstSelectable);
        return hasDay ? start : start.with(DayOfWeek.MONDAY).plusWeeks(1);
    }

    private static int maxWeekNo(List<PlanWeekDTO> weeks) {
        int max = 1;
        for (PlanWeekDTO w : weeks) if (w.getWeekNo() != null && w.getWeekNo() > max) max = w.getWeekNo();
        return Math.min(max, 52);
    }

    private static int firstWeekDayCount(List<PlanWeekDTO> weeks) {
        for (PlanWeekDTO w : weeks) {
            if (w.getWeekNo() != null && w.getWeekNo() == 1 && w.getTrainingDays() != null
                    && !w.getTrainingDays().isEmpty()) {
                return Math.max(1, Math.min(w.getTrainingDays().size(), 7));
            }
        }
        return 3;
    }

    private static int clampWeeks(Integer weeks) {
        if (weeks == null || weeks < 1 || weeks > 52) throw new BizException(ErrorCode.PARAM_INVALID, "训练周期 1-52");
        return weeks;
    }

    private static String text(Object raw, int max, String label) {
        if (raw == null) return null;
        String s = String.valueOf(raw).trim();
        if (s.isEmpty()) return null;
        if (s.length() > max) throw new BizException(ErrorCode.PARAM_INVALID, label + "最多 " + max + " 个字");
        return s;
    }

    private static Long longVal(Object raw) {
        if (raw == null || String.valueOf(raw).isBlank()) return null;
        try { return Long.valueOf(String.valueOf(raw).trim()); } catch (NumberFormatException e) { return null; }
    }

    private static Integer intVal(Object raw) {
        if (raw == null || String.valueOf(raw).isBlank()) return null;
        if (raw instanceof Number n) return n.intValue();
        try { return Integer.valueOf(String.valueOf(raw).trim()); } catch (NumberFormatException e) { return null; }
    }

    private static Map<String, Object> view(PlanTemplate t) {
        Map<String, Object> v = new LinkedHashMap<>();
        v.put("templateId", t.getTemplateId());
        v.put("name", t.getName());
        v.put("note", t.getNote());
        v.put("totalWeeks", t.getTotalWeeks());
        v.put("weeklyDays", t.getWeeklyDays());
        v.put("splitPattern", t.getSplitPattern());
        v.put("createdAt", t.getCreatedAt() == null ? null : t.getCreatedAt().format(FMT));
        v.put("updatedAt", t.getUpdatedAt() == null ? null : t.getUpdatedAt().format(FMT));
        return v;
    }
}
