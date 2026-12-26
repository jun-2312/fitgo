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
import java.util.List;

/**
 * 计划周期结束提醒：已派发计划最后一个训练日已过 → 提醒教练发起阶段复盘 / 续约 / 新版本。
 * 每个计划只提醒一次（Redis 去重）。
 */
@Component
public class PlanEndingJob {
    private static final Logger log = LoggerFactory.getLogger(PlanEndingJob.class);
    private final PlanMapper plans;
    private final ScheduleMapper schedules;
    private final RelationQueryService relations;
    private final NotifyService notify;
    private final StringRedisTemplate redis;

    public PlanEndingJob(PlanMapper plans, ScheduleMapper schedules, RelationQueryService relations,
                         NotifyService notify, StringRedisTemplate redis) {
        this.plans = plans;
        this.schedules = schedules;
        this.relations = relations;
        this.notify = notify;
        this.redis = redis;
    }

    @Scheduled(cron = "${fitgo.job.plan-ending-cron:0 20 9 * * *}")
    @DistributedJob(name = "plan-ending", ttlSeconds = 600)
    public void check() {
        LocalDate today = LocalDate.now();
        List<TrainingPlan> rows = plans.selectList(Wrappers.<TrainingPlan>lambdaQuery()
                .eq(TrainingPlan::getStatus, "DISPATCHED"));
        for (TrainingPlan p : rows) {
            try {
                checkOne(p, today);
            } catch (RuntimeException e) {
                log.warn("计划结束提醒失败 planId={}: {}", p.getPlanId(), e.getMessage());
            }
        }
    }

    void checkOne(TrainingPlan p, LocalDate today) {
        Long future = schedules.selectCount(Wrappers.<DailySchedule>lambdaQuery()
                .eq(DailySchedule::getPlanId, p.getPlanId())
                .ge(DailySchedule::getTrainDate, today));
        if (future != null && future > 0) return;
        RelationView r = relations.findById(p.getRelationId());
        // 只提醒仍在服务中或待复盘续约的关系：暂停（RS_05）不打扰、已解绑（RS_07）不再提醒。
        if (r == null || !("RS_04".equals(r.getRelationStatus()) || "RS_06".equals(r.getRelationStatus()))) return;
        // 状态判断放在去重之前：暂停期内不占用提醒键，恢复/续约后仍能正常收到周期结束提醒。
        String key = "fitgo:job:plan-end:" + p.getPlanId();
        if (!Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(key, "1", Duration.ofDays(30)))) return;
        notify.pushTo(r.getCoachId(), "PLAN_END",
                "第 " + p.getVersionNo() + " 版计划（" + p.getTotalWeeks() + " 周）已到周期末尾，请查看学员报告并发起阶段复盘、续约或新版本");
    }
}
