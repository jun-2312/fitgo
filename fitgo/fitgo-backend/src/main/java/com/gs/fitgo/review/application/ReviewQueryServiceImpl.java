package com.gs.fitgo.review.application;

import com.gs.fitgo.checkin.application.CheckinQueryService;
import com.gs.fitgo.common.api.dto.AttendanceView;
import com.gs.fitgo.common.api.dto.CoachEvaluationsView;
import com.gs.fitgo.common.api.dto.DailySetStat;
import com.gs.fitgo.common.api.dto.DayMark;
import com.gs.fitgo.common.api.dto.MetricView;
import com.gs.fitgo.common.api.dto.MuscleSetStat;
import com.gs.fitgo.common.api.dto.MuscleSetView;
import com.gs.fitgo.common.api.dto.PauseIntervalView;
import com.gs.fitgo.common.api.dto.PlanWindowStat;
import com.gs.fitgo.common.api.dto.ProfileDTO;
import com.gs.fitgo.common.api.dto.ReportFeedbackView;
import com.gs.fitgo.common.api.dto.RelationView;
import com.gs.fitgo.common.api.dto.ReportView;
import com.gs.fitgo.plan.application.PlanQueryService;
import com.gs.fitgo.common.port.StudentDirectory;
import com.gs.fitgo.common.util.PauseCalendar;
import com.gs.fitgo.profile.application.ProfileQueryService;
import com.gs.fitgo.relation.application.RelationQueryService;
import com.gs.fitgo.review.domain.Evaluation;
import com.gs.fitgo.review.domain.ReviewConclusion;
import com.gs.fitgo.review.repository.EvaluationMapper;
import com.gs.fitgo.review.repository.ReviewConclusionMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * M-07 阶段报告（API-26）。
 *
 * <p>口径固定为「每肌群每周有效组数」，而不是容量百分比：
 * 一条 t_set_record = 1 组，RPE &lt; 6 视为热身不计入，按 occurred_at 归入自然周，
 * 观察窗为最近 {@value #WEEKS} 个自然周（周一为界，含本周进行中）。
 * 参考区间是群体平均区间，只作提示，不构成达标或医学结论。
 */
@Service
@Transactional(readOnly = true)
public class ReviewQueryServiceImpl implements ReviewQueryService {

    private static final int WEEKS = 4;
    private static final DecimalFormat VOLUME_FMT = new DecimalFormat("#,###");

    /** 大肌群 10–20 组/周，小肌群 8–15 组/周（群体平均区间）。 */
    private static final Map<String, int[]> RANGE = Map.of(
            "胸", new int[]{10, 20},
            "背", new int[]{10, 20},
            "腿", new int[]{10, 20},
            "肩", new int[]{8, 15},
            "臂", new int[]{8, 15},
            "核心", new int[]{8, 15});

    private static final List<String> ORDER = List.of("胸", "背", "腿", "肩", "臂", "核心");

    /** 肌群别名归一化表；顺序有意义，先匹配到的优先。 */
    private static final Map<String, String> ALIAS = new LinkedHashMap<>();

    static {
        ALIAS.put("胸", "胸");
        ALIAS.put("chest", "胸");
        ALIAS.put("推", "胸");
        ALIAS.put("背", "背");
        ALIAS.put("back", "背");
        ALIAS.put("硬拉", "背");
        ALIAS.put("腿", "腿");
        ALIAS.put("下肢", "腿");
        ALIAS.put("leg", "腿");
        ALIAS.put("squat", "腿");
        ALIAS.put("蹲", "腿");
        ALIAS.put("肩", "肩");
        ALIAS.put("shoulder", "肩");
        ALIAS.put("臂", "臂");
        ALIAS.put("二头", "臂");
        ALIAS.put("三头", "臂");
        ALIAS.put("arm", "臂");
        ALIAS.put("核心", "核心");
        ALIAS.put("腹", "核心");
        ALIAS.put("abs", "核心");
        ALIAS.put("core", "核心");
    }

    private final CheckinQueryService checkins;
    private final ProfileQueryService profiles;
    private final RelationQueryService relations;
    private final PlanQueryService plans;
    private final ReportFeedbackService feedbacks;
    private final StudentDirectory students;

    public ReviewQueryServiceImpl(CheckinQueryService checkins, ProfileQueryService profiles,
                                  RelationQueryService relations, PlanQueryService plans,
                                  ReportFeedbackService feedbacks, StudentDirectory students) {
        this.checkins = checkins;
        this.profiles = profiles;
        this.relations = relations;
        this.plans = plans;
        this.feedbacks = feedbacks;
        this.students = students;
    }

    private ReviewConclusionMapper conclusionMapper;
    private EvaluationMapper evaluationMapper;
    private static final java.time.format.DateTimeFormatter EVAL_TIME_FMT =
            java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /** 可选注入：测试里不传也能跑，报告里结论为空即可。 */
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    public void setConclusionMapper(ReviewConclusionMapper conclusionMapper) {
        this.conclusionMapper = conclusionMapper;
    }

    /** 可选注入：测试里不传也能跑，教练评价接口返回空汇总即可。 */
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    public void setEvaluationMapper(EvaluationMapper evaluationMapper) {
        this.evaluationMapper = evaluationMapper;
    }

    @Override
    public CoachEvaluationsView coachEvaluations(Long coachId, int limit) {
        CoachEvaluationsView v = new CoachEvaluationsView();
        if (coachId == null || evaluationMapper == null) return v;
        List<Evaluation> all = evaluationMapper.selectList(Wrappers.<Evaluation>lambdaQuery()
                .eq(Evaluation::getCoachId, coachId)
                .orderByDesc(Evaluation::getUpdatedAt)
                .orderByDesc(Evaluation::getEvaluationId));
        int total = all == null ? 0 : all.size();
        v.setCount(total);
        if (total == 0) return v;
        int sum = 0;
        int valid = 0;
        for (Evaluation e : all) {
            if (e.getScore() != null) {
                sum += e.getScore();
                valid++;
            }
        }
        if (valid > 0) {
            v.setAvg(BigDecimal.valueOf(sum).divide(BigDecimal.valueOf(valid), 1, RoundingMode.HALF_UP));
        }
        int max = Math.min(Math.max(limit, 1), 50);
        List<CoachEvaluationsView.Row> rows = new ArrayList<>();
        for (int i = 0; i < Math.min(total, max); i++) {
            Evaluation e = all.get(i);
            CoachEvaluationsView.Row row = new CoachEvaluationsView.Row();
            row.setEvaluationId(e.getEvaluationId());
            row.setScore(e.getScore());
            row.setContent(e.getContent());
            row.setCycleNo(e.getCycleNo());
            String name = students == null ? null : students.displayName(e.getStudentId());
            row.setStudentName(name == null || name.isBlank()
                    ? "学员 " + String.valueOf(e.getStudentId()).replaceAll("^.*(\\d{4})$", "$1") : name);
            row.setEvaluatedAt(e.getUpdatedAt() == null ? "" : e.getUpdatedAt().format(EVAL_TIME_FMT));
            rows.add(row);
        }
        v.setRows(rows);
        return v;
    }

    @Override
    public AttendanceView attendance(Long relationId, Long studentId, int days) {
        // 与阶段报告的出勤日历同口径：按自然周（周一～周日）对齐，末周为进行中的本周，
        // 未来日期补成 FUTURE 空格；否则同一学员在学员端与教练端会错位一到几列。
        int request = days <= 0 ? 28 : Math.min(days, 120);
        int weeks = Math.max(1, (request + 6) / 7);
        int span = weeks * 7;
        LocalDate today = LocalDate.now();
        LocalDate from = today.with(DayOfWeek.MONDAY).minusWeeks(weeks - 1L);

        AttendanceView v = new AttendanceView();
        v.setStudentId(studentId);
        String name = students == null ? null : students.displayName(studentId);
        v.setStudentName(name == null || name.isBlank()
                ? "学员 " + String.valueOf(studentId).replaceAll("^.*(\\d{4})$", "$1") : name);
        v.setWindowStart(from.toString());
        v.setWindowEnd(today.toString());
        v.setWindowDays(span);

        PlanWindowStat planStat = relationId == null ? new PlanWindowStat()
                : plans.windowStat(relationId, from, today);
        // 暂停期豁免：暂停日整日不计入应练天数与缺勤，也不打断连续打卡；暂停期自己训练的仍算实练
        List<PauseIntervalView> pauses = relationId == null ? List.of() : relations.pauseIntervals(relationId);
        Map<String, Integer> donePerDay = new LinkedHashMap<>();
        for (DailySetStat s : checkins.dailyStats(studentId, from, today)) {
            donePerDay.put(s.getStatDate(), s.getSetsDone() == null ? 0 : s.getSetsDone());
        }

        int plannedDays = 0;
        int doneDays = 0;
        int missedDays = 0;
        int pausedDays = 0;
        for (int i = 0; i < span; i++) {
            LocalDate d = from.plusDays(i);
            Integer planned = planStat.getDailySets().get(d.toString());
            int p = planned == null ? 0 : planned;
            int done = donePerDay.getOrDefault(d.toString(), 0);
            boolean future = d.isAfter(today);
            boolean paused = !future && PauseCalendar.coversDay(pauses, d);
            if (!future) {
                if (p > 0 && !paused) {
                    plannedDays++;
                    if (done == 0) missedDays++;
                }
                if (done > 0) doneDays++;
                if (paused) pausedDays++;
            }

            DayMark mark = new DayMark();
            mark.setStatDate(d.toString());
            mark.setPlannedSets(p);
            mark.setDoneSets(done);
            mark.setState(future ? "FUTURE" : (paused && done == 0 ? "PAUSED" : state(mark)));
            v.getDays().add(mark);
        }
        v.setPlannedDays(plannedDays);
        v.setDoneDays(doneDays);
        v.setMissedDays(missedDays);
        v.setLastCheckinDate(checkins.lastCheckinDate(studentId));

        // 连续打卡：从今天（今天没练则从昨天）往回数连续有记录的自然日；暂停期且无记录的日子跳过不中断
        int streak = 0;
        LocalDate cursor = donePerDay.getOrDefault(today.toString(), 0) > 0 ? today : today.minusDays(1);
        for (int guard = 0; guard < span + 90; guard++) {
            if (donePerDay.getOrDefault(cursor.toString(), 0) > 0) {
                streak++;
                cursor = cursor.minusDays(1);
                continue;
            }
            if (PauseCalendar.coversDay(pauses, cursor)) {
                cursor = cursor.minusDays(1);
                continue;
            }
            break;
        }
        v.setStreakDays(streak);

        BigDecimal rate = percent(doneDays, Math.max(plannedDays, doneDays));
        String pauseNote = pausedDays > 0 ? " 暂停期 " + pausedDays + " 天已豁免，不计入应练。" : "";
        v.setNote((plannedDays == 0
                ? "窗口内没有已排日课，出勤暂不评价；先确认计划是否已派发。"
                : (rate.compareTo(BigDecimal.valueOf(80)) >= 0
                ? "应练 " + plannedDays + " 天、实练 " + doneDays + " 天，节奏稳定，能支撑渐进超负荷。"
                : "应练 " + plannedDays + " 天、实练 " + doneDays + " 天，缺 " + missedDays
                + " 天；缺勤会直接摊薄周组数，低于 60% 通常要先降计划量再谈加量。")) + pauseNote);
        return v;
    }

    @Override
    public ReportView report(Long relationId, Long studentId) {
        ReportView v = new ReportView();
        v.setCycleId(relationId);
        v.setStudentId(studentId);
        RelationView r = relations.findById(relationId);
        int cycleNo = r == null || r.getCycleNo() == null ? 1 : r.getCycleNo();
        v.setCycleNo(cycleNo);
        // 暂停区间：暂停日整天从应练天数 / 计划组数分母中豁免（windowStat 已按同口径过滤）
        List<PauseIntervalView> pauses = relations.pauseIntervals(relationId);
        if (conclusionMapper != null) {
            ReviewConclusion c = conclusionMapper.selectOne(Wrappers.<ReviewConclusion>lambdaQuery()
                    .eq(ReviewConclusion::getRelationId, relationId)
                    .eq(ReviewConclusion::getCycleNo, cycleNo));
            if (c != null) v.setConclusion(c.getContent());
        }
        String name = students == null ? null : students.displayName(studentId);
        v.setStudentName(name == null || name.isBlank()
                ? "学员 " + String.valueOf(studentId).replaceAll("^.*(\\d{4})$", "$1") : name);

        // 窗口：最近 4 个自然周，周一为界，末周为进行中的本周
        LocalDate today = LocalDate.now();
        LocalDate weekStart = today.with(DayOfWeek.MONDAY);
        LocalDate from = weekStart.minusWeeks(WEEKS - 1L);
        v.setWeeks(WEEKS);
        v.setWindowStart(from.toString());
        v.setWindowEnd(today.toString());

        PlanWindowStat planStat = plans.windowStat(relationId, from, today);
        List<MuscleSetStat> muscleRows = checkins.muscleStats(studentId, from, today);
        List<DailySetStat> dailyRows = checkins.dailyStats(studentId, from, today);
        ProfileDTO profile = profiles.myProfile(studentId);

        // ---------- 实练口径汇总 ----------
        int doneSets = 0;
        BigDecimal volume = BigDecimal.ZERO;
        BigDecimal rpeSum = BigDecimal.ZERO;
        Map<String, DayMark> dayMap = new LinkedHashMap<>();
        for (int i = 0; i < WEEKS * 7; i++) {
            String key = from.plusDays(i).toString();
            DayMark d = new DayMark();
            d.setStatDate(key);
            d.setPlannedSets(0);
            d.setDoneSets(0);
            dayMap.put(key, d);
        }
        for (DailySetStat s : dailyRows) {
            int sets = s.getSetsDone() == null ? 0 : s.getSetsDone();
            doneSets += sets;
            if (s.getVolumeKg() != null) volume = volume.add(s.getVolumeKg());
            if (s.getRpeSum() != null) rpeSum = rpeSum.add(s.getRpeSum());
            DayMark d = dayMap.get(s.getStatDate());
            if (d != null) d.setDoneSets(d.getDoneSets() + sets);
        }
        int plannedSetsTotal = planStat.getPlannedSets() == null ? 0 : planStat.getPlannedSets();
        int plannedDays = planStat.getPlannedDays() == null ? 0 : planStat.getPlannedDays();
        int doneDays = 0;
        for (Map.Entry<String, Integer> e : planStat.getDailySets().entrySet()) {
            DayMark d = dayMap.get(e.getKey());
            if (d != null) d.setPlannedSets(e.getValue());
        }
        int pausedDays = 0;
        for (DayMark d : dayMap.values()) {
            if (d.getDoneSets() > 0) doneDays++;
            LocalDate dDate = LocalDate.parse(d.getStatDate());
            boolean pausedDay = !dDate.isAfter(today) && PauseCalendar.coversDay(pauses, dDate)
                    && d.getPlannedSets() == 0 && d.getDoneSets() == 0;
            if (pausedDay) pausedDays++;
            d.setState(dDate.isAfter(today) ? "FUTURE" : (pausedDay ? "PAUSED" : state(d)));
            v.getDays().add(d);
        }

        v.setDoneSets(doneSets);
        v.setPlannedSets(plannedSetsTotal);
        v.setDoneDays(doneDays);
        v.setPlannedDays(plannedDays);
        v.setVolumeKg(volume.setScale(1, RoundingMode.HALF_UP));

        BigDecimal executionRate = percent(doneSets, plannedSetsTotal);
        v.setExecutionRate(executionRate);
        BigDecimal avgRpe = doneSets == 0 ? BigDecimal.ZERO
                : rpeSum.divide(BigDecimal.valueOf(doneSets), 1, RoundingMode.HALF_UP);
        v.setAvgRpe(avgRpe);

        // ---------- 肌群聚合 ----------
        Map<String, Agg> agg = new LinkedHashMap<>();
        int unmapped = 0;
        for (MuscleSetStat s : muscleRows) {
            int sets = s.getSetsDone() == null ? 0 : s.getSetsDone();
            String canonical = normalizeMuscle(s.getMuscle());
            if (canonical == null) {
                unmapped += sets;
                continue;
            }
            Agg a = agg.computeIfAbsent(canonical, k -> new Agg());
            a.setsDone += sets;
            if (s.getVolumeKg() != null) a.volume = a.volume.add(s.getVolumeKg());
            a.rpeWeighted = a.rpeWeighted.add(nz(s.getAvgRpe()).multiply(BigDecimal.valueOf(sets)));
            a.weight += sets;
            a.trainDays = Math.max(a.trainDays, s.getTrainDays() == null ? 0 : s.getTrainDays());
        }
        for (Map.Entry<String, Integer> e : planStat.getMuscleSets().entrySet()) {
            String canonical = normalizeMuscle(e.getKey());
            if (canonical == null) continue;
            Agg a = agg.computeIfAbsent(canonical, k -> new Agg());
            a.setsPlanned += e.getValue() == null ? 0 : e.getValue();
        }
        v.setUnmappedSets(unmapped);

        List<MuscleSetView> muscles = new ArrayList<>();
        for (Map.Entry<String, Agg> e : agg.entrySet()) {
            muscles.add(muscleView(e.getKey(), e.getValue(), profile, doneSets, doneDays));
        }
        muscles.sort(Comparator.comparingInt((MuscleSetView m) -> {
            int i = ORDER.indexOf(m.getMuscle());
            return i < 0 ? 99 : i;
        }).thenComparing(MuscleSetView::getMuscle));
        v.setMuscles(muscles);

        // ---------- 指标卡（每项都带算法与读法） ----------
        boolean canJudge = ReportRuleCalculator.canJudge(doneSets, doneDays);
        int inRange = 0;
        int below = 0;
        int above = 0;
        int plannedMuscles = 0;       // 计划安排了训练的肌群数
        int trainedMuscles = 0;       // 窗口内有有效打卡记录的肌群数
        int trainedUnplanned = 0;     // 计划未列但实际练到的肌群（历史版本或加练）
        for (MuscleSetView m : muscles) {
            boolean planned = m.getSetsPlanned() != null && m.getSetsPlanned() > 0;
            boolean trained = m.getSetsDone() != null && m.getSetsDone() > 0;
            if (planned) {
                plannedMuscles++;
            }
            if (trained) {
                trainedMuscles++;
                if (!planned) trainedUnplanned++;
            }
            switch (m.getVerdict() == null ? "" : m.getVerdict()) {
                case "IN_RANGE" -> inRange++;
                case "BELOW" -> below++;
                case "ABOVE" -> above++;
                default -> { }
            }
        }

        String pausedHint = pausedDays > 0 ? " 暂停期 " + pausedDays + " 天已从分母豁免。" : "";
        MetricView rate = metric("executionRate", "组数执行率", executionRate.toPlainString(), "%",
                "完成组数 ÷ 计划组数。计划组数来自本周期已派发的日课目标，不是按天折算；暂停期日课不计入分母。",
                plannedSetsTotal == 0 ? "本周期还没有已派发的日课，暂时算不出执行率。"
                        : (executionRate.compareTo(BigDecimal.valueOf(85)) >= 0
                        ? "补练和加练都已计入，接近排满，说明计划量对你目前是可完成的。"
                        : "差额主要来自没练完的最后几组；先看是时间不够还是重量太重。") + pausedHint,
                plannedSetsTotal == 0 ? "normal" : (executionRate.compareTo(BigDecimal.valueOf(85)) >= 0 ? "good"
                        : executionRate.compareTo(BigDecimal.valueOf(60)) >= 0 ? "normal" : "warn"));
        rate.setPercent(executionRate.intValue());
        v.getMetrics().add(rate);

        BigDecimal attendance = percent(doneDays, plannedDays);
        MetricView att = metric("attendance", "出勤", doneDays + " / " + plannedDays, "天",
                "实练天数 ÷ 应练天数。应练天数按日课排期算，含已排未练；同一天练两次只算一天；暂停期整天豁免不计入应练。",
                (plannedDays == 0 ? "本周期没有排课，出勤暂不评价。"
                        : (attendance.compareTo(BigDecimal.valueOf(80)) >= 0
                        ? "节奏稳定，这个频率足以支撑渐进超负荷。"
                        : "缺的课会直接摊薄周组数，缺两次以上通常就要下调当周计划量。")) + pausedHint,
                plannedDays == 0 ? "normal" : (attendance.compareTo(BigDecimal.valueOf(80)) >= 0 ? "good"
                        : attendance.compareTo(BigDecimal.valueOf(60)) >= 0 ? "normal" : "warn"));
        att.setPercent(attendance.intValue());
        v.getMetrics().add(att);

        // 累计容量按肌群拆分：合计仍是全部有效组之和，但每块肌肉各占多少必须看得见，
        // 否则会误把总数当成「某个部位」的量，也会因跨部位混加而失真。
        List<Map.Entry<String, Agg>> volEntries = new ArrayList<>(agg.entrySet());
        volEntries.removeIf(e -> e.getValue().volume.compareTo(BigDecimal.ZERO) <= 0);
        volEntries.sort((x, y) -> y.getValue().volume.compareTo(x.getValue().volume));
        List<MetricView.Part> volParts = new ArrayList<>();
        BigDecimal mappedVolume = BigDecimal.ZERO;
        for (Map.Entry<String, Agg> e : volEntries) {
            Agg a = e.getValue();
            mappedVolume = mappedVolume.add(a.volume);
            MetricView.Part p = new MetricView.Part();
            p.setLabel(e.getKey());
            p.setValue(VOLUME_FMT.format(a.volume));
            p.setUnit("kg");
            long pct = volume.compareTo(BigDecimal.ZERO) > 0
                    ? a.volume.multiply(BigDecimal.valueOf(100))
                            .divide(volume, 0, RoundingMode.HALF_UP).longValue()
                    : 0;
            p.setNote(pct + "% · " + a.setsDone + " 组");
            volParts.add(p);
        }
        BigDecimal otherVolume = volume.subtract(mappedVolume);
        if (otherVolume.compareTo(BigDecimal.ONE) > 0) {
            MetricView.Part p = new MetricView.Part();
            p.setLabel("未归属肌群");
            p.setValue(VOLUME_FMT.format(otherVolume));
            p.setUnit("kg");
            p.setNote("早期记录缺动作信息，未映射到肌群");
            volParts.add(p);
        }
        StringBuilder volNote = new StringBuilder();
        if (volParts.isEmpty()) {
            volNote.append("窗口内还没有可统计的有效组容量。");
        } else {
            volNote.append("这是全部肌群的合计容量，不是单个部位。按肌群拆开：");
            int shown = Math.min(volParts.size(), 5);
            for (int i = 0; i < shown; i++) {
                MetricView.Part p = volParts.get(i);
                if (i > 0) volNote.append("、");
                volNote.append(p.getLabel()).append(" ").append(p.getValue()).append(" kg");
            }
            if (volParts.size() > shown) volNote.append(" 等 ").append(volParts.size()).append(" 项");
            volNote.append("。跨部位不能直接比较（深蹲一组顶卧推好几组），容量只用于观察总训练量；");
            volNote.append("判断某个部位练够没有，看下方该肌群的周组数判定。");
        }
        MetricView vol = metric("volume", "累计容量", VOLUME_FMT.format(volume), "kg",
                "窗口内全部有效组（RPE ≥ 6）的 Σ（重量 × 次数）之和，跨所有肌群合计；每组按所属动作归口到唯一肌群，不会重复计入。",
                volNote.toString(), "normal");
        if (!volParts.isEmpty()) vol.setParts(volParts);
        v.getMetrics().add(vol);

        MetricView rpeM = metric("rpe", "平均 RPE", avgRpe.toPlainString(), "",
                "所有有效组 RPE 的平均值。RPE 10 = 当组再也做不出一次标准动作。",
                doneSets == 0 ? "还没有可统计的组。"
                        : (avgRpe.compareTo(BigDecimal.valueOf(8.8)) > 0
                        ? "整体接近力竭。连续两周这样，建议在块末安排减载。"
                        : avgRpe.compareTo(BigDecimal.valueOf(7)) < 0
                        ? "整体偏轻，若目标是增长，可在动作不变的前提下加重量或加次数。"
                        : "落在常规训练区间，说明留了 1~3 次余力，可持续推进。"),
                doneSets == 0 ? "normal" : (avgRpe.compareTo(BigDecimal.valueOf(8.8)) > 0 ? "warn"
                        : avgRpe.compareTo(BigDecimal.valueOf(7)) < 0 ? "normal" : "good"));
        v.getMetrics().add(rpeM);

        // 训练时长与组间歇实测值：经 M-05 只读接口获取，用于核对训练密度、恢复是否充分
        {
            com.gs.fitgo.common.api.dto.TrainingLoadView load = checkins.trainingLoad(studentId, from, today);
            if (load == null) load = new com.gs.fitgo.common.api.dto.TrainingLoadView();  // 单测 mock 或降级时按 0 处理
            int totalMin = load.getTotalDurationMin();
            int recorded = load.getRecordedSessions();
            int restSamples = load.getRestSamples();
            int avgRest = load.getAvgRestSec();
            int perSession = recorded > 0 ? totalMin / recorded : 0;
            String durNote = recorded == 0
                    ? "窗口内还没有记录训练总时长。打卡时填写「本次训练时长」后，这里会统计总量与单次均值，用于核对是否超量。"
                    : ("共 " + recorded + " 次训练记录，单次平均 " + perSession + " 分钟。"
                    + (perSession > 120 ? "单次偏长，注意总时长过长常伴随组数堆砌与恢复不足，建议核对是否该安排减载周。"
                    : perSession < 30 ? "单次偏短，可能是热身占比高或训练量不足，也可能是漏记，先核对记录完整性。"
                    : "单次落在常见抗阻训练区间（约 45–90 分钟），可结合平均 RPE 与周组数一起看负荷。"));
            v.getMetrics().add(metric("trainingDuration", "训练时长", String.valueOf(totalMin), "分钟",
                    "窗口内已填「本次训练时长」的会话合计（学员实测），未填的会话不计入；配合平均 RPE 与周组数核对训练密度。",
                    durNote, recorded > 0 && perSession > 120 ? "warn" : "normal"));
            if (restSamples > 0) {
                String restNote = "基于 " + restSamples + " 组实测组间歇。"
                        + (avgRest < 60 ? "明显偏短，复合动作通常需要 120–180 秒、孤立动作 60–90 秒；恢复不足会让下一组次数掉得比预期快。"
                        : avgRest > 240 ? "偏长，训练密度被拉低；若不是刻意练力量/爆发，可对照计划里的组间歇设置收紧。"
                        : "落在常见区间，可与计划里的组间歇设置对照，看实际执行是否偏离。");
                v.getMetrics().add(metric("restInterval", "平均组间歇", String.valueOf(avgRest), "秒",
                        "窗口内已记录「实测组间歇」的组的平均值，未记录的不计入；用于核对计划 rest_sec 与实际恢复是否一致。",
                        restNote, (avgRest < 60 || avgRest > 240) ? "warn" : "normal"));
            }
        }

        // 部位覆盖回答「计划安排了或实际练到的部位，有没有打卡记录」，不再拿 IN_RANGE 当分子：
        // 样本不足时所有肌群都不下判定（INSUFFICIENT），旧口径会显示 0 / N，与打卡记录明显不同步。
        int coverageBase = plannedMuscles + trainedUnplanned;
        int covered = trainedMuscles;
        String coverTone;
        String coverNote;
        // 覆盖必须落到具体部位：卡片上直接列出每个部位「已打卡 / 未见记录」，弹窗里给出组数明细，
        // 不能只给 2 / 3 让学员自己猜是哪几个部位。
        List<MetricView.Part> coverParts = new ArrayList<>();
        List<String> coveredNames = new ArrayList<>();
        List<String> missingNames = new ArrayList<>();
        for (MuscleSetView m : muscles) {
            boolean planned = m.getSetsPlanned() != null && m.getSetsPlanned() > 0;
            boolean trained = m.getSetsDone() != null && m.getSetsDone() > 0;
            if (!planned && !trained) continue;
            MetricView.Part p = new MetricView.Part();
            p.setLabel(m.getMuscle());
            p.setUnit("");
            if (trained) {
                coveredNames.add(m.getMuscle());
                p.setValue("已打卡");
                String note = m.getSetsDone() + " 组有效训练";
                if (m.getWeeklySets() != null) {
                    note += " · 周均 " + num(m.getWeeklySets()) + " 组";
                }
                p.setNote(planned ? note : note + " · 计划未列（加练/旧计划）");
                p.setTone("good");
            } else {
                missingNames.add(m.getMuscle());
                p.setValue("未见记录");
                p.setNote("计划 " + m.getSetsPlanned() + " 组，窗口内还没打卡");
                p.setTone("warn");
            }
            coverParts.add(p);
        }
        if (coverageBase == 0) {
            coverNote = "窗口内既没有已派发的训练安排，也没有归属到肌群的打卡记录，无法评估覆盖。";
            coverTone = "normal";
        } else {
            StringBuilder cn = new StringBuilder();
            if (plannedMuscles == 0) {
                cn.append("窗口内没有已派发计划，仅统计到实际练到的 ")
                        .append(coveredNames.isEmpty() ? "—" : String.join("、", coveredNames))
                        .append(" 共 ").append(trainedMuscles).append(" 个部位有打卡记录。");
            } else if (covered < coverageBase) {
                cn.append("计划安排或涉及训练的 ").append(coverageBase).append(" 个部位：")
                        .append("已打卡 ").append(covered).append(" 个")
                        .append(coveredNames.isEmpty() ? "" : "（" + String.join("、", coveredNames) + "）")
                        .append("；未见记录 ").append(missingNames.size()).append(" 个（")
                        .append(String.join("、", missingNames))
                        .append("）。未见记录属于缺卡或未开始，不是练少了，先把记录补齐。");
            } else {
                cn.append("计划安排或涉及训练的 ").append(coverageBase).append(" 个部位都已有打卡记录")
                        .append(coveredNames.isEmpty() ? "" : "：" + String.join("、", coveredNames))
                        .append("。");
            }
            if (plannedMuscles > 0) {
                if (!canJudge) {
                    cn.append("窗口内有效 ").append(doneSets).append(" 组、").append(doneDays)
                            .append(" 个训练日，未达到下判定的样本门槛（")
                            .append(ReportRuleCalculator.MIN_SETS_TO_JUDGE).append(" 组且 ")
                            .append(ReportRuleCalculator.MIN_DAYS_TO_JUDGE).append(" 天），暂不判断各部位组数是否够，")
                            .append("覆盖只表示已经练到。");
                } else {
                    cn.append("剂量上：").append(inRange).append(" 个在参考区间");
                    if (below > 0) cn.append("、").append(below).append(" 个低于下限");
                    if (above > 0) cn.append("、").append(above).append(" 个高于上限");
                    cn.append("（区间按你的画像调整，详见下方各肌群判定）。");
                }
            }
            coverNote = cn.toString();
            coverTone = covered < coverageBase ? "warn"
                    : (!canJudge || inRange == 0 ? "normal" : (inRange == covered ? "good" : "normal"));
        }
        MetricView cover = metric("coverage", "部位覆盖", covered + " / " + coverageBase, "个部位",
                "窗口内已有有效打卡记录的肌群数 ÷「计划安排到或实际练到」的肌群总数。只回答练没练到，不评价组数够不够。",
                coverNote, coverTone);
        if (!coverParts.isEmpty()) cover.setParts(coverParts);
        v.getMetrics().add(cover);

        // ---------- 训练水平、判定门槛与结论 ----------
        v.setLevelTag(profile == null ? "" : profile.getLevelTag());

        v.setDataSufficient(canJudge);
        if (!canJudge) {
            v.setWithheldNote(doneSets == 0
                    ? "窗口内没有有效打卡组，本报告不产生剂量判定，只反映计划排布。"
                    : "窗口内有效 " + doneSets + " 组、分布在 " + doneDays + " 个训练日，少于判定门槛（"
                    + ReportRuleCalculator.MIN_SETS_TO_JUDGE + " 组且 "
                    + ReportRuleCalculator.MIN_DAYS_TO_JUDGE + " 个训练日），"
                    + "因此不做「练够没练够」的判定：样本太少时少练和少记分不清。");
        }
        StringBuilder rb = new StringBuilder();
        for (MuscleSetView m : muscles) {
            if (rb.length() > 0) rb.append("；");
            rb.append(m.getMuscle()).append(" ").append(m.getMinSets()).append("–").append(m.getMaxSets())
                    .append(" 组/周（").append(m.getRangeBasis()).append("）");
            if (rb.length() > 160) break;
        }
        v.setRuleBasis(rb.length() == 0
                ? "本周期还没有可归类的肌群，未生成参考区间。" : rb.toString());

        // 结论按「能说的先说」：未打卡 → 样本不足 → 低于 → 高于 → 在区间
        for (MuscleSetView m : muscles) {
            if (!"NOT_STARTED".equals(m.getVerdict())) continue;
            v.getHighlights().add(m.getMuscle() + " 计划了 " + m.getSetsPlanned() + " 组（周均 "
                    + num(m.getWeeklyPlanned()) + " 组），窗口内没有完成记录——这是缺卡，不是练少了，"
                    + "先把打卡补齐，剂量如何要等有记录再谈。");
            break;
        }
        if (!canJudge) {
            v.getHighlights().add(v.getWithheldNote());
        } else {
            for (MuscleSetView m : muscles) {
                if (!"BELOW".equals(m.getVerdict())) continue;
                if (v.getHighlights().size() >= 3) break;
                v.getHighlights().add(m.getMuscle() + " " + num(m.getWeeklySets())
                        + " 组/周，低于该学员的参考下限 " + m.getMinSets()
                        + "，差 " + num(BigDecimal.valueOf(m.getMinSets()).subtract(m.getWeeklySets()))
                        + " 组/周（区间按画像下调过，不是群体基准）。");
            }
            for (MuscleSetView m : muscles) {
                if (!"ABOVE".equals(m.getVerdict())) continue;
                v.getHighlights().add(m.getMuscle() + " " + num(m.getWeeklySets())
                        + " 组/周，超过上限 " + m.getMaxSets() + " 组，先看恢复与关节反应，再决定是否维持。");
                break;
            }
            if (inRange > 0) {
                StringBuilder sb = new StringBuilder();
                for (MuscleSetView m : muscles) {
                    if ("IN_RANGE".equals(m.getVerdict())) {
                        if (sb.length() > 0) sb.append("、");
                        sb.append(m.getMuscle());
                    }
                }
                v.getHighlights().add(sb + " 已落在该学员的参考区间，保持当前剂量即可。");
            }
        }
        if (unmapped > 0) {
            v.getHighlights().add("有 " + unmapped + " 组无法归属肌群（早期记录缺动作信息），未参与判定。");
        }
        if (v.getHighlights().isEmpty()) {
            v.getHighlights().add("本周期还没有可说的结论：先把一次完整训练记录下来。");
        }

        // ---------- 教练批注与学员主观反馈 ----------
        List<ReportFeedbackView> notes = feedbacks.list(relationId, relationId);
        List<ReportFeedbackView> selfReports = new ArrayList<>();
        for (ReportFeedbackView n : notes) {
            if ("COACH".equals(n.getAuthorRole())) {
                v.setCoachNote(n);
            } else {
                selfReports.add(n);
            }
        }
        // 只回传最近 5 条主观反馈，避免报告无限膨胀
        if (selfReports.size() > 5) selfReports = new ArrayList<>(selfReports.subList(selfReports.size() - 5, selfReports.size()));
        v.setSelfReports(selfReports);
        if (v.getCoachNote() == null) {
            v.getHighlights().add("以上为系统按规则生成的观察，教练还没有批注；有矛盾时以教练判断为准。");
        } else {
            v.getHighlights().add("教练已于 " + v.getCoachNote().getCreatedAt() + " 批注，冲突时以教练判断为准。");
        }

        v.setDisclaimer("口径：一条打卡记录 = 1 组，RPE < 6 记为热身不计入；组数按发生时间归入自然周；"
                + "复合动作只按计划标注的主肌群计 1 组，跨部位刺激会被低估。"
                + "参考区间以剂量-反应研究的群体平均为基准，再按训练水平、目标倾向与关节限制逐项调整，"
                + "调整过程写在各肌群的「区间依据」里；它不是医学结论，也不代表个人最佳剂量，"
                + "且窗口内有效组少于 " + ReportRuleCalculator.MIN_SETS_TO_JUDGE + " 组或训练日少于 "
                + ReportRuleCalculator.MIN_DAYS_TO_JUDGE + " 天时不产生判定。最终以教练判断为准。");
        v.setGeneratedAt(LocalDateTime.now().toString());
        return v;
    }

    private static MuscleSetView muscleView(String muscle, Agg a, ProfileDTO profile,
                                            int windowSets, int windowDays) {
        ReportRuleCalculator.Rule rule = ReportRuleCalculator.ruleFor(muscle, profile);
        BigDecimal weekly = BigDecimal.valueOf(a.setsDone)
                .divide(BigDecimal.valueOf(WEEKS), 1, RoundingMode.HALF_UP);
        BigDecimal weeklyPlanned = BigDecimal.valueOf(a.setsPlanned)
                .divide(BigDecimal.valueOf(WEEKS), 1, RoundingMode.HALF_UP);

        MuscleSetView m = new MuscleSetView();
        m.setMuscle(muscle);
        m.setSetsDone(a.setsDone);
        m.setSetsPlanned(a.setsPlanned);
        m.setWeeklySets(weekly);
        m.setWeeklyPlanned(weeklyPlanned);
        m.setVolumeKg(a.volume.setScale(1, RoundingMode.HALF_UP));
        m.setAvgRpe(a.weight == 0 ? BigDecimal.ZERO
                : a.rpeWeighted.divide(BigDecimal.valueOf(a.weight), 1, RoundingMode.HALF_UP));
        m.setTrainDays(a.trainDays);
        m.setMinSets(rule.min());
        m.setMaxSets(rule.max());
        m.setRangeBasis(rule.basis());
        boolean canJudge = ReportRuleCalculator.canJudge(windowSets, windowDays);

        if (a.setsDone == 0 && a.setsPlanned == 0) {
            m.setVerdict("NO_PLAN");
            m.setVerdictText("本周期未安排");
        } else if (a.setsDone == 0) {
            // 有计划但一组没做：不能说「低于参考区间」，否则会被读成「练少了」
            m.setVerdict("NOT_STARTED");
            m.setVerdictText("计划 " + num(weeklyPlanned) + " 组/周，未打卡");
        } else if (!canJudge) {
            // 窗口整体样本不足：只报事实，不下剂量结论
            m.setVerdict("INSUFFICIENT");
            m.setVerdictText("样本不足，暂不判定");
        } else if (weekly.compareTo(BigDecimal.valueOf(rule.min())) < 0) {
            m.setVerdict("BELOW");
            m.setVerdictText("低于下限 " + num(BigDecimal.valueOf(rule.min()).subtract(weekly)) + " 组/周");
        } else if (weekly.compareTo(BigDecimal.valueOf(rule.max())) > 0) {
            m.setVerdict("ABOVE");
            m.setVerdictText("高于上限 " + num(weekly.subtract(BigDecimal.valueOf(rule.max()))) + " 组/周");
        } else {
            m.setVerdict("IN_RANGE");
            m.setVerdictText("在参考区间内");
        }

        String dayPart = a.trainDays == 0 ? ""
                : a.trainDays == 1
                ? "；集中在 1 个训练日" + (a.setsDone >= 10 ? "，建议拆到 2 天以改善单次质量" : "")
                : "；分散在 " + a.trainDays + " 个训练日";
        m.setExplain(WEEKS + " 周实练 " + a.setsDone + " 组（计划 " + a.setsPlanned + " 组），周均 "
                + num(weekly) + " 组；该学员的参考区间 " + rule.min() + "–" + rule.max() + " 组/周"
                + "（" + rule.basis() + "）" + dayPart
                + (canJudge ? "。" : "；窗口样本不足 " + ReportRuleCalculator.MIN_SETS_TO_JUDGE + " 组/"
                + ReportRuleCalculator.MIN_DAYS_TO_JUDGE + " 天，不下剂量结论。"));
        return m;
    }

    /** 去掉多余的 .0：1.0 显示成 1，1.5 保留。 */
    private static String num(BigDecimal v) {
        BigDecimal s = v.stripTrailingZeros();
        return s.scale() <= 0 ? s.toBigInteger().toString() : s.toPlainString();
    }

    private static String state(DayMark d) {
        if (d.getPlannedSets() > 0) {
            if (d.getDoneSets() >= d.getPlannedSets()) return "DONE";
            if (d.getDoneSets() > 0) return "PARTIAL";
            return "MISSED";
        }
        return d.getDoneSets() > 0 ? "EXTRA" : "REST";
    }

    private static MetricView metric(String key, String label, String value, String unit,
                                     String explain, String note, String tone) {
        MetricView m = new MetricView();
        m.setKey(key);
        m.setLabel(label);
        m.setValue(value);
        m.setUnit(unit);
        m.setExplain(explain);
        m.setNote(note);
        m.setTone(tone);
        return m;
    }

    private static BigDecimal percent(int numerator, int denominator) {
        if (denominator <= 0) return BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);
        return BigDecimal.valueOf(numerator).multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(denominator), 1, RoundingMode.HALF_UP);
    }

    private static BigDecimal nz(BigDecimal v) { return v == null ? BigDecimal.ZERO : v; }

    /** 脏值（空、纯数字、无法识别的写法）一律返回 null，由调用方计入「未归属」。 */
    static String normalizeMuscle(String raw) {
        if (raw == null) return null;
        String v = raw.trim();
        if (v.isEmpty() || v.matches("\\d+")) return null;
        String low = v.toLowerCase(Locale.ROOT);
        for (Map.Entry<String, String> e : ALIAS.entrySet()) {
            if (low.contains(e.getKey())) return e.getValue();
        }
        return null;
    }

    /** 单肌群的累加器；rpeWeighted 用于按组数加权求平均 RPE。 */
    private static final class Agg {
        int setsDone;
        int setsPlanned;
        BigDecimal volume = BigDecimal.ZERO;
        BigDecimal rpeWeighted = BigDecimal.ZERO;
        int weight;
        int trainDays;
    }
}
