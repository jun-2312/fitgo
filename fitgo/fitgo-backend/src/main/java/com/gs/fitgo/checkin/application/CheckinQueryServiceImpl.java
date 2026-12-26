package com.gs.fitgo.checkin.application;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.gs.fitgo.checkin.domain.CheckinSummary;
import com.gs.fitgo.checkin.domain.SetRecord;
import com.gs.fitgo.checkin.domain.CheckinDomainRules;
import com.gs.fitgo.checkin.repository.CheckinMapper;
import com.gs.fitgo.checkin.repository.SummaryMapper;
import com.gs.fitgo.common.api.dto.DailySetStat;
import com.gs.fitgo.common.api.dto.DashboardView;
import com.gs.fitgo.common.api.dto.ExerciseCurveExercise;
import com.gs.fitgo.common.api.dto.ExerciseCurvePoint;
import com.gs.fitgo.common.api.dto.ExerciseCurveView;
import com.gs.fitgo.common.api.dto.ExerciseProgressPoint;
import com.gs.fitgo.common.api.dto.LastPerformanceSet;
import com.gs.fitgo.common.api.dto.LastPerformanceSetRow;
import com.gs.fitgo.common.api.dto.LastPerformanceView;
import com.gs.fitgo.common.api.dto.MuscleSetStat;
import com.gs.fitgo.common.api.dto.PhotoTimelineItem;
import com.gs.fitgo.common.api.dto.SetRecordView;
import com.gs.fitgo.common.api.dto.SummaryView;
import com.gs.fitgo.common.api.dto.TrainingLoadView;
import com.gs.fitgo.common.photo.PhotoService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
public class CheckinQueryServiceImpl implements CheckinQueryService {
    private final SummaryMapper summaries;
    private final CheckinMapper sets;
    private final PhotoService photos;

    public CheckinQueryServiceImpl(SummaryMapper summaries, CheckinMapper sets, PhotoService photos) {
        this.summaries = summaries;
        this.sets = sets;
        this.photos = photos;
    }

    @Override
    public TrainingLoadView trainingLoad(Long studentId, LocalDate from, LocalDate to) {
        TrainingLoadView v = new TrainingLoadView();
        if (studentId == null || from == null || to == null) return v;
        LocalDateTime f = from.atStartOfDay();
        LocalDateTime t = to.plusDays(1).atStartOfDay();
        Map<String, Object> d = sets.durationStats(studentId, f, t);
        Map<String, Object> r = sets.restStats(studentId, f, t);
        v.setTotalDurationMin(intOf(d == null ? null : d.get("totalDurationMin")));
        v.setRecordedSessions(intOf(d == null ? null : d.get("recordedSessions")));
        v.setRestSamples(intOf(r == null ? null : r.get("restSamples")));
        v.setAvgRestSec(intOf(r == null ? null : r.get("avgRestSec")));
        v.setTimedSets(intOf(r == null ? null : r.get("timedSets")));
        return v;
    }

    private static int intOf(Object o) {
        if (o instanceof Number n) return (int) Math.round(n.doubleValue());
        if (o == null) return 0;
        try { return (int) Math.round(Double.parseDouble(String.valueOf(o))); } catch (RuntimeException e) { return 0; }
    }

    @Override
    public SummaryView latest(Long studentId) {
        CheckinSummary s = summaries.selectOne(Wrappers.<CheckinSummary>lambdaQuery()
                .eq(CheckinSummary::getStudentId, studentId)
                .orderByDesc(CheckinSummary::getStatDate).last("LIMIT 1"));
        return view(s);
    }

    @Override
    public List<SummaryView> recent(Long studentId, int days) {
        int n = Math.min(Math.max(days, 1), 90);
        List<CheckinSummary> rows = summaries.selectList(Wrappers.<CheckinSummary>lambdaQuery()
                .eq(CheckinSummary::getStudentId, studentId)
                .ge(CheckinSummary::getStatDate, LocalDate.now().minusDays(n - 1L))
                .orderByAsc(CheckinSummary::getStatDate));
        List<SummaryView> out = new ArrayList<>();
        for (CheckinSummary s : rows) out.add(view(s));
        return out;
    }

    @Override
    public DashboardView dashboard(Long studentId) {
        DashboardView d = new DashboardView();
        d.setStudentId(studentId);
        List<SummaryView> last = recent(studentId, 7);
        d.setLast7Days(last);
        SummaryView lv = latest(studentId);
        d.setExecutionRate(lv == null ? BigDecimal.ZERO : lv.getExecutionRate());
        d.setFreeTraining(lv != null && lv.getPlannedSets() != null && lv.getPlannedSets() <= 0);
        d.setVolumeKg(lv == null ? BigDecimal.ZERO : lv.getVolumeKg());
        d.setStreakDays(lv == null ? 0 : lv.getStreakDays());
        return d;
    }

    @Override
    public List<SetRecordView> detail(Long studentId, String date) {
        LocalDate day = (date == null || date.isBlank()) ? LocalDate.now() : LocalDate.parse(date);
        List<SetRecord> rows = sets.selectList(Wrappers.<SetRecord>lambdaQuery()
                .eq(SetRecord::getStudentId, studentId)
                .ge(SetRecord::getOccurredAt, day.atStartOfDay())
                .lt(SetRecord::getOccurredAt, day.plusDays(1).atStartOfDay())
                .orderByAsc(SetRecord::getOccurredAt).orderByAsc(SetRecord::getSetNo));
        List<SetRecordView> out = new ArrayList<>();
        for (SetRecord r : rows) {
            SetRecordView v = new SetRecordView();
            v.setRecordId(r.getRecordId());
            v.setSetNo(r.getSetNo());
            v.setActualExercise(r.getActualExercise());
            v.setPlanExerciseId(r.getPlanExerciseId());
            v.setWeightKg(r.getWeightKg());
            v.setReps(r.getReps());
            v.setRpe(r.getRpe());
            // 与成绩进步曲线完全同口径：仅负重 >0、1~10 次、RPE ≥ 6 的正式组展示估算 1RM
            v.setEstimated1Rm(CheckinDomainRules.isE1rmEligible(r.getWeightKg(), r.getReps(), r.getRpe())
                    ? CheckinDomainRules.epley1Rm(r.getWeightKg(), r.getReps()) : null);
            v.setRestActualSec(r.getRestActualSec());
            v.setDurationSec(r.getDurationSec());
            v.setOccurredAt(r.getOccurredAt() == null ? "" : r.getOccurredAt().toString());
            List<String> photoKeys = PhotoService.splitKeys(r.getPhotoKey());
            if (!photoKeys.isEmpty()) {
                v.setPhotoKey(r.getPhotoKey());
                v.setPhotoKeys(photoKeys);
                List<String> urls = new ArrayList<>();
                for (String k : photoKeys) urls.add(photos.issueDownloadUrl(k));
                v.setPhotoUrls(urls);
                v.setPhotoUrl(urls.get(0));
            }
            out.add(v);
        }
        return out;
    }

    @Override
    public List<MuscleSetStat> muscleStats(Long studentId, LocalDate from, LocalDate to) {
        if (studentId == null || from == null || to == null) return List.of();
        return sets.muscleStats(studentId, from.atStartOfDay(), to.plusDays(1).atStartOfDay());
    }

    @Override
    public List<DailySetStat> dailyStats(Long studentId, LocalDate from, LocalDate to) {
        if (studentId == null || from == null || to == null) return List.of();
        return sets.dailyStats(studentId, from.atStartOfDay(), to.plusDays(1).atStartOfDay());
    }

    @Override
    public String lastCheckinDate(Long studentId) {
        return studentId == null ? null : sets.lastCheckinDate(studentId);
    }

    @Override
    public List<ExerciseProgressPoint> exerciseProgress(Long studentId, int days) {
        if (studentId == null) return List.of();
        int span = Math.min(Math.max(days, 7), 180);
        LocalDate from = LocalDate.now().minusDays(span - 1L);
        return sets.exerciseProgress(studentId, from.atStartOfDay());
    }

    @Override
    public ExerciseCurveView exerciseCurve(Long studentId, int days) {
        ExerciseCurveView view = new ExerciseCurveView();
        int repCap = CheckinDomainRules.E1RM_MAX_REPS;
        int span = Math.min(Math.max(days, 14), 180);
        view.setRepCap(repCap);
        view.setWindowDays(span);
        view.setTotalExercises(0);
        view.setExercises(new ArrayList<>());
        if (studentId == null) return view;

        LocalDate from = LocalDate.now().minusDays(span - 1L);
        LocalDateTime fromAt = from.atStartOfDay();
        List<ExerciseCurvePoint> weighted = sets.exerciseCurvePoints(studentId, fromAt, repCap);
        List<ExerciseCurvePoint> bodyweight = sets.bodyweightCurvePoints(studentId, fromAt);
        if ((weighted == null || weighted.isEmpty()) && (bodyweight == null || bodyweight.isEmpty())) return view;

        // 按「动作 + 指标类型」分组：负重动作按估算 1RM(kg)，自重动作按最高有效次数(次)
        Map<String, List<ExerciseCurvePoint>> byExercise = new LinkedHashMap<>();
        if (weighted != null) for (ExerciseCurvePoint p : weighted) {
            if (p == null || p.getStatDate() == null || p.getExerciseName() == null
                    || p.getExerciseName().isBlank() || p.getE1rmKg() == null) continue;
            p.setMetricType("E1RM");
            p.setMetricValue(p.getE1rmKg());
            byExercise.computeIfAbsent(p.getExerciseName() + "|E1RM", k -> new ArrayList<>()).add(p);
        }
        if (bodyweight != null) for (ExerciseCurvePoint p : bodyweight) {
            if (p == null || p.getStatDate() == null || p.getExerciseName() == null
                    || p.getExerciseName().isBlank() || p.getMetricValue() == null) continue;
            p.setMetricType("REPS");
            p.setWeightKg(BigDecimal.ZERO);
            if (p.getReps() == null) p.setReps(p.getMetricValue().intValue());
            byExercise.computeIfAbsent(p.getExerciseName() + "|REPS", k -> new ArrayList<>()).add(p);
        }

        List<ExerciseCurveExercise> list = new ArrayList<>();
        for (Map.Entry<String, List<ExerciseCurvePoint>> e : byExercise.entrySet()) {
            List<ExerciseCurvePoint> pts = e.getValue();
            pts.sort(Comparator.comparing(ExerciseCurvePoint::getStatDate));
            ExerciseCurvePoint best = pts.get(0);
            for (ExerciseCurvePoint p : pts) {
                if (p.getMetricValue().compareTo(best.getMetricValue()) > 0) best = p;   // 并列时保留更早达成的那天
            }
            ExerciseCurveExercise item = new ExerciseCurveExercise();
            item.setExerciseName(pts.get(0).getExerciseName());
            item.setMetricType(pts.get(0).getMetricType());
            item.setPoints(pts);
            item.setSessions(pts.size());
            item.setFirst(pts.get(0));
            item.setLatest(pts.get(pts.size() - 1));
            item.setBest(best);
            list.add(item);
        }
        list.sort(Comparator.comparing((ExerciseCurveExercise c) -> c.getLatest().getStatDate()).reversed()
                .thenComparing(ExerciseCurveExercise::getExerciseName)
                .thenComparing(ExerciseCurveExercise::getMetricType));
        view.setExercises(list);
        view.setTotalExercises(list.size());
        return view;
    }

    @Override
    public List<LastPerformanceView> lastPerformance(Long studentId, List<String> exerciseNames) {
        if (studentId == null || exerciseNames == null || exerciseNames.isEmpty()) return List.of();
        LinkedHashSet<String> names = new LinkedHashSet<>();
        for (String raw : exerciseNames) {
            if (raw == null) continue;
            String name = raw.trim();
            if (name.length() > 60) name = name.substring(0, 60);
            if (!name.isEmpty()) names.add(name);
            if (names.size() >= 12) break;                 // 单次最多查 12 个动作，避免超长 IN 列表
        }
        if (names.isEmpty()) return List.of();
        LocalDateTime before = LocalDate.now().atStartOfDay();
        List<LastPerformanceSetRow> rows = sets.lastPerformanceSets(studentId, before, new ArrayList<>(names));
        if (rows == null || rows.isEmpty()) return List.of();

        Map<String, LastPerformanceView> byExercise = new LinkedHashMap<>();
        for (LastPerformanceSetRow r : rows) {
            if (r == null || r.getExerciseName() == null || r.getSetNo() == null) continue;
            LastPerformanceView item = byExercise.computeIfAbsent(r.getExerciseName(), k -> {
                LastPerformanceView v = new LastPerformanceView();
                v.setExerciseName(k);
                v.setStatDate(r.getStatDate());
                v.setSets(new ArrayList<>());
                return v;
            });
            LastPerformanceSet set = new LastPerformanceSet();
            set.setSetNo(r.getSetNo());
            set.setWeightKg(r.getWeightKg());
            set.setReps(r.getReps());
            item.getSets().add(set);
        }
        for (LastPerformanceView v : byExercise.values()) {
            v.getSets().sort(Comparator.comparing(LastPerformanceSet::getSetNo));
        }
        return new ArrayList<>(byExercise.values());
    }

    static SummaryView view(CheckinSummary s) {
        if (s == null) return null;
        SummaryView v = new SummaryView();
        v.setStatDate(s.getStatDate() == null ? "" : s.getStatDate().toString());
        v.setPlannedSets(s.getPlannedSets());
        v.setDoneSets(s.getDoneSets());
        v.setExecutionRate(s.getExecutionRate());
        v.setVolumeKg(s.getVolumeKg());
        v.setStreakDays(s.getStreakDays());
        return v;
    }

    @Override
    public List<PhotoTimelineItem> photoTimeline(Long studentId, int limit) {
        if (studentId == null) return List.of();
        int max = Math.min(Math.max(limit, 1), 60);
        List<SetRecord> rows = sets.selectList(Wrappers.<SetRecord>lambdaQuery()
                .eq(SetRecord::getStudentId, studentId)
                .isNotNull(SetRecord::getPhotoKey)
                .ne(SetRecord::getPhotoKey, "")
                .orderByDesc(SetRecord::getOccurredAt)
                .last("LIMIT 40"));
        DateTimeFormatter d = DateTimeFormatter.ofPattern("yyyy-MM-dd");
        DateTimeFormatter t = DateTimeFormatter.ofPattern("HH:mm");
        List<PhotoTimelineItem> out = new ArrayList<>();
        for (SetRecord r : rows) {
            List<String> keys = PhotoService.splitKeys(r.getPhotoKey());
            for (String key : keys) {
                if (out.size() >= max) return out;
                PhotoTimelineItem it = new PhotoTimelineItem();
                it.setRecordId(r.getRecordId());
                LocalDateTime at = r.getOccurredAt();
                it.setDate(at == null ? "" : at.format(d));
                it.setTime(at == null ? "" : at.format(t));
                it.setExerciseName(r.getActualExercise() == null || r.getActualExercise().isBlank()
                        ? "训练打卡" : r.getActualExercise());
                String lower = key.toLowerCase();
                it.setMediaType(lower.endsWith(".mp4") || lower.endsWith(".mov") || lower.endsWith(".webm")
                        ? "VIDEO" : "IMAGE");
                it.setUrl(photos.issueDownloadUrl(key));
                out.add(it);
            }
        }
        return out;
    }
}
