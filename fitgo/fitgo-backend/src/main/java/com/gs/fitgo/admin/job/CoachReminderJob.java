package com.gs.fitgo.admin.job;

import com.gs.fitgo.checkin.application.CheckinQueryService;
import com.gs.fitgo.common.api.dto.DailySetStat;
import com.gs.fitgo.common.api.dto.PauseIntervalView;
import com.gs.fitgo.common.api.dto.PlanVersionDTO;
import com.gs.fitgo.common.api.dto.RelationView;
import com.gs.fitgo.common.job.DistributedJob;
import com.gs.fitgo.common.notify.NotifyService;
import com.gs.fitgo.common.port.StudentDirectory;
import com.gs.fitgo.plan.application.PlanQueryService;
import com.gs.fitgo.relation.application.RelationQueryService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * 教练端主动提醒（每天 09:25）：原来定时任务只提醒学员，教练感知不到「学员断练」「新关系久未派计划」「学员长期暂停」。
 * 复用关系状态白名单 + Redis 每日去重；同一关系同一类提醒每天至多一条，避免轰炸。多实例由 @DistributedJob 互斥。
 * 规则参数（application.yml 可调）：
 *  - fitgo.remind.coach-idle-days：过去 N 天（不含今天）无任何打卡且已有派发计划 → 提醒教练跟进；
 *  - fitgo.remind.coach-no-plan-days：关系确认超过 N 天仍没有任何版本计划 → 提醒教练尽快派发；
 *  - fitgo.remind.coach-pause-days：暂停（RS_05）持续超过 N 天 → 提醒教练确认是否恢复。
 */
@Component
public class CoachReminderJob {
    private static final Logger log = LoggerFactory.getLogger(CoachReminderJob.class);

    private final RelationQueryService relations;
    private final PlanQueryService plans;
    private final CheckinQueryService checkins;
    private final StudentDirectory students;
    private final NotifyService notify;
    private final StringRedisTemplate redis;
    private final int idleDays;
    private final int noPlanDays;
    private final int pauseDays;

    public CoachReminderJob(RelationQueryService relations, PlanQueryService plans,
                            CheckinQueryService checkins, StudentDirectory students,
                            NotifyService notify, StringRedisTemplate redis,
                            @Value("${fitgo.remind.coach-idle-days:3}") int idleDays,
                            @Value("${fitgo.remind.coach-no-plan-days:2}") int noPlanDays,
                            @Value("${fitgo.remind.coach-pause-days:7}") int pauseDays) {
        this.relations = relations;
        this.plans = plans;
        this.checkins = checkins;
        this.students = students;
        this.notify = notify;
        this.redis = redis;
        this.idleDays = idleDays;
        this.noPlanDays = noPlanDays;
        this.pauseDays = pauseDays;
    }

    @Scheduled(cron = "${fitgo.job.coach-remind-cron:0 25 9 * * *}")
    @DistributedJob(name = "coach-remind", ttlSeconds = 600)
    public void remind() {
        LocalDateTime now = LocalDateTime.now();
        LocalDate today = now.toLocalDate();
        List<RelationView> rows = relations.listByStatus(List.of("RS_04", "RS_05", "RS_06"));
        for (RelationView r : rows) {
            try {
                remindOne(r, today, now);
            } catch (RuntimeException e) {
                log.warn("教练跟进提醒失败 relationId={}: {}",
                        r == null ? null : r.getRelationId(), e.getMessage());
            }
        }
    }

    void remindOne(RelationView r, LocalDate today, LocalDateTime now) {
        if (r == null || r.getCoachId() == null || r.getStudentId() == null) return;
        String status = r.getRelationStatus();
        String name = displayName(r.getStudentId());
        List<PlanVersionDTO> versions = plans.versions(r.getRelationId());
        boolean hasPlan = versions != null && !versions.isEmpty();
        boolean hasDispatched = hasPlan && versions.stream().anyMatch(v -> "DISPATCHED".equals(v.getStatus()));

        if ("RS_04".equals(status) || "RS_06".equals(status)) {
            // 规则 1：已有派发计划，但过去 N 天（不含今天）完全没有打卡 → 断练预警
            if (hasDispatched && idleDays > 0 && idleDaysFor(r.getStudentId(), today) >= idleDays) {
                if (firstToday("idle", r, today)) {
                    String last = checkins.lastCheckinDate(r.getStudentId());
                    notify.pushTo(r.getCoachId(), "COACH_REMIND",
                            "学员「" + name + "」已连续 " + idleDays + " 天未打卡（最近一次："
                                    + (last == null || last.isBlank() ? "暂无记录" : last) + "），建议主动跟进并确认训练安排");
                }
            }
            // 规则 2：服务中且确认已超过 N 天，但至今没有任何版本计划 → 派计划提醒
            if ("RS_04".equals(status) && !hasPlan && noPlanDays > 0) {
                LocalDateTime started = parseTime(r.getStartedAt());
                if (started != null && started.isBefore(now.minusDays(noPlanDays))) {
                    if (firstToday("no-plan", r, today)) {
                        notify.pushTo(r.getCoachId(), "COACH_REMIND",
                                "学员「" + name + "」确认绑定已超过 " + noPlanDays + " 天，但还没有派发任何训练计划，请尽快到「计划编制」完成并派发");
                    }
                }
            }
        } else if ("RS_05".equals(status) && pauseDays > 0) {
            // 规则 3：暂停持续过久 → 提醒教练确认是否恢复或正式解绑
            LocalDateTime pauseStart = openPauseStart(r.getRelationId());
            if (pauseStart != null && pauseStart.isBefore(now.minusDays(pauseDays))) {
                if (firstToday("pause", r, today)) {
                    long days = Math.max(pauseDays, ChronoUnit.DAYS.between(pauseStart.toLocalDate(), today));
                    notify.pushTo(r.getCoachId(), "COACH_REMIND",
                            "学员「" + name + "」已暂停 " + days + " 天（自 " + pauseStart.toLocalDate() + "），请与学员确认是否恢复服务或解绑关系");
                }
            }
        }
    }

    /** 过去 N 天（不含今天，避免当天还没练就误报）没有有效打卡的天数；用来判断是否达到 idleDays。 */
    private int idleDaysFor(Long studentId, LocalDate today) {
        if (idleDays <= 0) return 0;
        LocalDate from = today.minusDays(idleDays);
        LocalDate to = today.minusDays(1);
        List<DailySetStat> stats = checkins.dailyStats(studentId, from, to);
        int activeDays = 0;
        if (stats != null) {
            for (DailySetStat s : stats) if (s != null && s.getSetsDone() != null && s.getSetsDone() > 0) activeDays++;
        }
        // 连续 N 天都没有打卡等价于窗口内活跃天数为 0
        return activeDays == 0 ? idleDays : 0;
    }

    private LocalDateTime openPauseStart(Long relationId) {
        List<PauseIntervalView> intervals = relations.pauseIntervals(relationId);
        if (intervals == null) return null;
        for (PauseIntervalView p : intervals) {
            if (p != null && p.getPauseEnd() == null && p.getPauseStart() != null) return p.getPauseStart();
        }
        return null;
    }

    private boolean firstToday(String kind, RelationView r, LocalDate today) {
        String key = "fitgo:job:coach-remind:" + kind + ":" + r.getRelationId() + ":" + today;
        return Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(key, "1", Duration.ofDays(2)));
    }

    private String displayName(Long studentId) {
        String n = students.displayName(studentId);
        if (n == null || n.isBlank()) {
            String id = String.valueOf(studentId);
            return "学员" + id.substring(Math.max(0, id.length() - 4));
        }
        return n;
    }

    private static LocalDateTime parseTime(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            return LocalDateTime.parse(raw.trim());
        } catch (RuntimeException e) {
            return null;
        }
    }
}
