package com.gs.fitgo.review.application;

import com.gs.fitgo.checkin.application.CheckinQueryService;
import com.gs.fitgo.common.api.dto.DailySetStat;
import com.gs.fitgo.common.api.dto.RelationView;
import com.gs.fitgo.common.api.dto.StudentScheduleView;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.common.port.StudentDirectory;
import com.gs.fitgo.plan.application.PlanQueryService;
import com.gs.fitgo.relation.application.RelationQueryService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 教练工作台周历：按周汇总名下学员的日课状态（已完成/部分/漏练/待练/休息）与负荷风险。 */
@Service
@Transactional(readOnly = true)
public class CoachWorkbenchService {
    private final RelationQueryService relations;
    private final PlanQueryService plans;
    private final CheckinQueryService checkins;
    private final TrainingLoadService loads;
    private final StudentDirectory directory;

    public CoachWorkbenchService(RelationQueryService relations, PlanQueryService plans,
                                 CheckinQueryService checkins, TrainingLoadService loads,
                                 StudentDirectory directory) {
        this.relations = relations;
        this.plans = plans;
        this.checkins = checkins;
        this.loads = loads;
        this.directory = directory;
    }

    public Map<String, Object> week(Long coachId, LocalDate from, LocalDate to) {
        if (coachId == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        LocalDate today = LocalDate.now();
        LocalDate start = from == null ? today.with(java.time.DayOfWeek.MONDAY) : from;
        LocalDate end = to == null ? start.plusDays(6) : to;
        if (end.isBefore(start)) throw new BizException(ErrorCode.PARAM_INVALID, "结束日期不能早于开始日期");
        if (ChronoUnit.DAYS.between(start, end) > 30) throw new BizException(ErrorCode.PARAM_INVALID, "一次最多查看 31 天");

        List<Map<String, Object>> students = new ArrayList<>();
        for (RelationView rel : relations.listByCoach(coachId)) {
            String st = rel.getRelationStatus();
            if (!"RS_04".equals(st) && !"RS_05".equals(st) && !"RS_06".equals(st)) continue;
            Long sid = rel.getStudentId();

            Map<String, StudentScheduleView> schedByDate = new HashMap<>();
            try {
                for (StudentScheduleView sv : plans.studentSchedules(rel.getRelationId(), sid)) {
                    if (sv.getTrainDate() != null) schedByDate.put(sv.getTrainDate(), sv);
                }
            } catch (Exception ignored) {
                // 计划读取失败不影响其余学员展示
            }
            Map<String, DailySetStat> statByDate = new HashMap<>();
            for (DailySetStat ds : checkins.dailyStats(sid, start, end)) {
                if (ds.getStatDate() != null) statByDate.put(ds.getStatDate(), ds);
            }

            List<Map<String, Object>> days = new ArrayList<>();
            int doneDays = 0, missedDays = 0, trainDays = 0;
            for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) {
                String key = d.toString();
                StudentScheduleView sv = schedByDate.get(key);
                DailySetStat ds = statByDate.get(key);
                int doneSets = ds == null || ds.getSetsDone() == null ? 0 : ds.getSetsDone();
                double volume = ds == null || ds.getVolumeKg() == null ? 0 : ds.getVolumeKg().doubleValue();
                int plannedSets = 0;
                if (sv != null && sv.getItems() != null) {
                    for (StudentScheduleView.PlanItem it : sv.getItems()) plannedSets += it.getSets() == null ? 0 : it.getSets();
                }
                String status;
                if (sv != null) {
                    trainDays++;
                    if ("DONE".equals(sv.getScheduleStatus())) status = "DONE";
                    else if (doneSets > 0 && plannedSets > 0 && doneSets >= plannedSets) status = "DONE";
                    else if (doneSets > 0) status = "PARTIAL";
                    else if (d.isBefore(today)) status = "MISSED";
                    else if (d.isEqual(today)) status = "PENDING";
                    else status = "PLANNED";
                    if ("DONE".equals(status)) doneDays++;
                    if ("MISSED".equals(status)) missedDays++;
                } else if (doneSets > 0) {
                    status = "EXTRA";
                    doneDays++;
                } else {
                    status = "REST";
                }
                Map<String, Object> cell = new LinkedHashMap<>();
                cell.put("date", key);
                cell.put("status", status);
                cell.put("plannedSets", plannedSets);
                cell.put("doneSets", doneSets);
                cell.put("volumeKg", Math.round(volume * 10) / 10.0);
                days.add(cell);
            }

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("relationId", rel.getRelationId());
            row.put("studentId", sid);
            row.put("studentName", displayName(rel));
            row.put("relationStatus", st);
            row.put("lastCheckinDate", rel.getLastCheckinDate());
            row.put("trainDays", trainDays);
            row.put("doneDays", doneDays);
            row.put("missedDays", missedDays);
            row.put("days", days);
            try {
                Map<String, Object> load = loads.load(rel, 8);
                row.put("loadRisk", load.get("risk"));
                row.put("loadRatio", load.get("ratio"));
                row.put("loadAdvice", load.get("advice"));
            } catch (Exception e) {
                row.put("loadRisk", "OK");
            }
            students.add(row);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("from", start.toString());
        out.put("to", end.toString());
        out.put("today", today.toString());
        out.put("students", students);
        return out;
    }

    /** 学员展示名：账号昵称/姓名 → 关系视图姓名 → ID 后 4 位兜底。 */
    private String displayName(RelationView rel) {
        String name = rel.getStudentId() == null ? null : directory.displayName(rel.getStudentId());
        if (name == null || name.isBlank()) name = rel.getStudentName();
        if (name != null && !name.isBlank()) return name;
        String id = String.valueOf(rel.getStudentId() == null ? "" : rel.getStudentId());
        return id.isEmpty() ? "学员" : "学员 " + id.substring(Math.max(0, id.length() - 4));
    }
}
