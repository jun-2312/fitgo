package com.gs.fitgo.common.event;

import com.gs.fitgo.common.notify.NotifyService;
import com.gs.fitgo.common.port.GrantPolicy;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** 异步监听器：授权变更清缓存（≤1 s 生效）并通知；打卡提交触发教练端同步提醒（≤5 s）。 */
@Component
public class NotifyAndSnapshotListener {
    private final NotifyService notifyService;
    private final GrantPolicy policy;

    public NotifyAndSnapshotListener(NotifyService notifyService, GrantPolicy policy) {
        this.notifyService = notifyService;
        this.policy = policy;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onGrantChanged(GrantChangedEvent e) {
        policy.evict(e.getRelationId());
        notifyService.push("GRANT_CHANGED", e.getRelationId(),
                (e.isGranted() ? "已开启：" : "已撤销：") + e.getGrantType().getLabel());
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onCheckinSubmitted(CheckinSubmittedEvent e) {
        notifyService.push("CHECKIN_SYNC", e.getStudentId(), "有新的打卡记录，教练端已同步汇总快照");
    }
}
