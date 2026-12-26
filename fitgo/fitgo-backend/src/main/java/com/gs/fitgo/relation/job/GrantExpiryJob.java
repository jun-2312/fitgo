package com.gs.fitgo.relation.job;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.gs.fitgo.common.job.DistributedJob;
import com.gs.fitgo.common.notify.NotifyService;
import com.gs.fitgo.common.port.StudentDirectory;
import com.gs.fitgo.relation.domain.DataGrant;
import com.gs.fitgo.relation.domain.GuidanceRelation;
import com.gs.fitgo.relation.repository.GrantMapper;
import com.gs.fitgo.relation.repository.RelationMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 授权到期提醒：授权最长 90 天，到期前 3 天提醒学员重新确认（教练同步收到提示），
 * 避免「关系还在服务中、教练突然看不到数据」的静默失效。
 */
@Component
public class GrantExpiryJob {
    private static final Logger log = LoggerFactory.getLogger(GrantExpiryJob.class);
    private static final int AHEAD_DAYS = 3;
    private final GrantMapper grants;
    private final RelationMapper relations;
    private final StudentDirectory students;
    private final NotifyService notify;
    private final StringRedisTemplate redis;

    public GrantExpiryJob(GrantMapper grants, RelationMapper relations, StudentDirectory students,
                          NotifyService notify, StringRedisTemplate redis) {
        this.grants = grants;
        this.relations = relations;
        this.students = students;
        this.notify = notify;
        this.redis = redis;
    }

    @Scheduled(cron = "${fitgo.job.grant-expiry-cron:0 15 9 * * *}")
    @DistributedJob(name = "grant-expiry", ttlSeconds = 600)
    public void check() {
        LocalDateTime now = LocalDateTime.now();
        LocalDate today = now.toLocalDate();
        List<DataGrant> rows = grants.selectList(Wrappers.<DataGrant>lambdaQuery()
                .eq(DataGrant::getIsGranted, 1)
                .isNull(DataGrant::getRevokedAt)
                .gt(DataGrant::getValidUntil, now)
                .le(DataGrant::getValidUntil, now.plusDays(AHEAD_DAYS)));
        for (DataGrant g : rows) {
            try {
                notifyOne(g, today);
            } catch (RuntimeException e) {
                log.warn("授权到期提醒失败 grantId={}: {}", g.getGrantId(), e.getMessage());
            }
        }
    }

    void notifyOne(DataGrant g, LocalDate today) {
        String key = "fitgo:job:grant-expire:" + g.getGrantId() + ":" + today;
        if (!Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(key, "1", Duration.ofDays(2)))) return;
        GuidanceRelation r = relations.selectById(g.getRelationId());
        if (r == null || !("RS_04".equals(r.getRelationStatus()) || "RS_06".equals(r.getRelationStatus()))) return;
        String due = g.getValidUntil().toLocalDate().toString();
        String label = grantLabel(g.getGrantType());
        notify.pushTo(r.getStudentId(), "GRANT_EXPIRE",
                "你的「" + label + "」授权将于 " + due + " 到期，请到「数据授权」页重新确认是否继续开启");
        String name = students.displayName(r.getStudentId());
        notify.pushTo(r.getCoachId(), "GRANT_EXPIRE",
                "学员" + (name == null || name.isBlank() ? "" : "「" + name + "」") + "的「" + label + "」授权将于 " + due + " 到期");
    }

    private static String grantLabel(String type) {
        return switch (type == null ? "" : type) {
            case "PROFILE_BODY" -> "画像体测";
            case "PLAN_SCHEDULE" -> "计划日课";
            case "CHECKIN_DETAIL" -> "打卡明细";
            case "BODY_REPORT" -> "身体指标报告";
            default -> "数据";
        };
    }
}
