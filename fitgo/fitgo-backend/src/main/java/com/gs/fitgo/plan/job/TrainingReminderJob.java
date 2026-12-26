package com.gs.fitgo.plan.job;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.gs.fitgo.common.api.dto.RelationView;
import com.gs.fitgo.common.job.DistributedJob;
import com.gs.fitgo.common.notify.NotifyService;
import com.gs.fitgo.plan.domain.DailySchedule;
import com.gs.fitgo.plan.domain.TrainingPlan;
import com.gs.fitgo.plan.repository.PlanMapper;
import com.gs.fitgo.plan.repository.ScheduleMapper;
import com.gs.fitgo.relation.application.RelationQueryService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * 训练提醒：派发时写入的 reminder_at 以前没有任何调度器消费，现在每分钟扫一次当日已到点的日课，
 * 推一条站内消息（同一日课同日只提醒一次，用 Redis 键去重）。
 */
@Component
public class TrainingReminderJob {
    private static final Logger log = LoggerFactory.getLogger(TrainingReminderJob.class);
    private final ScheduleMapper schedules;
    private final PlanMapper plans;
    private final RelationQueryService relations;
    private final NotifyService notify;
    private final StringRedisTemplate redis;

    public TrainingReminderJob(ScheduleMapper schedules, PlanMapper plans, RelationQueryService relations,
                               NotifyService notify, StringRedisTemplate redis) {
        this.schedules = schedules;
        this.plans = plans;
        this.relations = relations;
        this.notify = notify;
        this.redis = redis;
    }

    @Scheduled(fixedDelayString = "${fitgo.job.remind-interval-ms:60000}", initialDelayString = "${fitgo.job.remind-initial-delay-ms:20000}")
    @DistributedJob(name = "training-remind", ttlSeconds = 110)
    public void remind() {
        LocalDate today = LocalDate.now();
        LocalTime now = LocalTime.now();
        List<DailySchedule> rows = schedules.selectList(Wrappers.<DailySchedule>lambdaQuery()
                .eq(DailySchedule::getTrainDate, today)
                .in(DailySchedule::getScheduleStatus, List.of("PENDING", "CONFIRMED"))
                .isNotNull(DailySchedule::getReminderAt)
                .le(DailySchedule::getReminderAt, now));
        for (DailySchedule s : rows) {
            try {
                remindOne(s, today);
            } catch (RuntimeException e) {
                log.warn("训练提醒失败 scheduleId={}: {}", s.getScheduleId(), e.getMessage());
            }
        }
    }

    void remindOne(DailySchedule s, LocalDate today) {
        TrainingPlan p = s.getPlanId() == null ? null : plans.selectById(s.getPlanId());
        if (p == null || !"DISPATCHED".equals(p.getStatus())) return;
        RelationView r = relations.findById(p.getRelationId());
        // 只在「服务中」（RS_04）提醒学员训练：暂停（RS_05）、周期复盘（RS_06）、已解绑（RS_07）都不再催促。
        if (r == null || !"RS_04".equals(r.getRelationStatus())) return;
        // 关系状态校验放在去重之前：暂停当天不占用去重键，恢复后当天仍能收到提醒。
        String key = "fitgo:job:train-remind:" + s.getScheduleId() + ":" + today;
        Boolean first = redis.opsForValue().setIfAbsent(key, "1", Duration.ofDays(2));
        if (!Boolean.TRUE.equals(first)) return;
        String body = "PENDING".equals(s.getScheduleStatus())
                ? "今天有训练课，请先到「今日任务」确认接收计划，确认后即可打卡"
                : "今天有训练课（" + (s.getReminderAt() == null ? "" : s.getReminderAt()) + "），练完记得逐组打卡";
        notify.pushTo(r.getStudentId(), "TRAIN_REMIND", body);
    }
}
