package com.gs.fitgo.common.notify;

import com.gs.fitgo.common.job.DistributedJob;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 站内消息保留期清理：t_notification 原来只增不减，长期运行会无限膨胀。
 * 默认保留 90 天（fitgo.notify.retain-days 可调），每天凌晨清理一次；多实例下由 @DistributedJob 互斥。
 */
@Component
public class NotifyCleanupJob {
    private static final Logger log = LoggerFactory.getLogger(NotifyCleanupJob.class);
    private final NotifyService notify;
    private final int retainDays;

    public NotifyCleanupJob(NotifyService notify,
                            @Value("${fitgo.notify.retain-days:90}") int retainDays) {
        this.notify = notify;
        this.retainDays = retainDays;
    }

    @Scheduled(cron = "${fitgo.job.notify-cleanup-cron:0 30 3 * * *}")
    @DistributedJob(name = "notify-cleanup", ttlSeconds = 600)
    public void cleanup() {
        int days = Math.max(1, retainDays);
        LocalDateTime cutoff = LocalDateTime.now().minusDays(days);
        int removed = notify.purgeOlderThan(cutoff);
        if (removed > 0) {
            log.info("站内消息保留期清理完成：删除 {} 条（早于 {}）", removed, cutoff);
        }
    }
}
