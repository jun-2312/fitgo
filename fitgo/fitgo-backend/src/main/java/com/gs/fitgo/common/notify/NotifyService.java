package com.gs.fitgo.common.notify;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.gs.fitgo.common.api.dto.NotifyPageView;
import com.gs.fitgo.common.api.dto.NotifyView;
import com.gs.fitgo.common.domain.Notification;
import com.gs.fitgo.common.repository.NotificationMapper;
import com.gs.fitgo.common.util.SnowflakeId;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * CMP-03 站内消息：落 t_notification 持久化（原来只写 Redis 列表，30 天过期 / 每人 100 条 / 重启即丢）。
 * 推送失败不影响主业务：这里用独立事务（REQUIRES_NEW 语义由调用方事务外的写入保证），
 * 消息中心读取最近 20 条并回填已读状态（read_at 为空即未读）。
 */
@Service
public class NotifyService {
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final int MAX_CONTENT = 500;
    private final NotificationMapper mapper;

    public NotifyService(NotificationMapper mapper) {
        this.mapper = mapper;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void push(String eventType, Long refId, String content) {
        pushTo(refId, eventType, content);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void pushTo(Long userId, String eventType, String content) {
        if (userId == null) return;
        String body = content == null ? "" : content;
        if (body.length() > MAX_CONTENT) body = body.substring(0, MAX_CONTENT);
        LocalDateTime now = LocalDateTime.now();
        Notification n = new Notification();
        n.setNotificationId(SnowflakeId.next());
        n.setUserId(userId);
        n.setEventType(eventType == null ? "SYSTEM" : eventType);
        n.setContent(body);
        n.setCreatedAt(now);
        mapper.insert(n);
    }

    @Transactional(readOnly = true)
    public List<Notification> latest(Long userId, int limit) {
        if (userId == null) return List.of();
        return mapper.selectList(Wrappers.<Notification>lambdaQuery()
                .eq(Notification::getUserId, userId)
                .orderByDesc(Notification::getCreatedAt)
                .orderByDesc(Notification::getNotificationId)
                .last("LIMIT " + Math.max(1, limit)));
    }

    /** 兼容旧接口：最近 20 条拼成 "时间 | 事件码 | 内容"。 */
    @Transactional(readOnly = true)
    public List<String> listRecent(Long userId) {
        List<String> out = new ArrayList<>();
        for (Notification n : latest(userId, 20)) out.add(line(n));
        return out;
    }

    @Transactional(readOnly = true)
    public List<NotifyView> listStructured(Long userId) {
        List<NotifyView> out = new ArrayList<>();
        for (Notification n : latest(userId, 20)) {
            out.add(view(n, line(n)));
        }
        return out;
    }

    /**
     * 游标分页：按 notificationId 倒序，beforeId 为空取最新一页；多取 1 条判断是否还有更早消息。
     * 返回本页条目、下一页游标、以及该账号全部未读数（供顶栏角标）。
     */
    @Transactional(readOnly = true)
    public NotifyPageView page(Long userId, Long beforeId, int limit) {
        int size = Math.min(Math.max(limit, 1), 50);
        NotifyPageView out = new NotifyPageView();
        if (userId == null) {
            out.setItems(List.of());
            out.setUnread(0);
            return out;
        }
        List<Notification> rows = mapper.selectList(Wrappers.<Notification>lambdaQuery()
                .eq(Notification::getUserId, userId)
                .lt(beforeId != null, Notification::getNotificationId, beforeId)
                .orderByDesc(Notification::getCreatedAt)
                .orderByDesc(Notification::getNotificationId)
                .last("LIMIT " + (size + 1)));
        boolean hasMore = rows.size() > size;
        if (hasMore) rows = rows.subList(0, size);
        List<NotifyView> items = new ArrayList<>();
        for (Notification n : rows) items.add(view(n, line(n)));
        out.setItems(items);
        out.setHasMore(hasMore);
        if (hasMore && !items.isEmpty()) out.setNextBeforeId(items.get(items.size() - 1).getId());
        out.setUnread(unreadCount(userId));
        return out;
    }

    /** 保留期清理：删除 cutoff 之前的历史消息（无论是否已读），返回删除条数。 */
    @Transactional
    public int purgeOlderThan(LocalDateTime cutoff) {
        if (cutoff == null) return 0;
        return mapper.delete(Wrappers.<Notification>lambdaQuery()
                .lt(Notification::getCreatedAt, cutoff));
    }

    @Transactional
    public void markRead(Long userId, List<String> ids, boolean all) {
        if (userId == null) return;
        LocalDateTime now = LocalDateTime.now();
        if (all) {
            mapper.update(null, Wrappers.<Notification>lambdaUpdate()
                    .eq(Notification::getUserId, userId)
                    .isNull(Notification::getReadAt)
                    .set(Notification::getReadAt, now));
            return;
        }
        Set<Long> targets = new LinkedHashSet<>();
        if (ids != null) {
            for (String id : ids) {
                if (id == null || id.isBlank()) continue;
                try { targets.add(Long.parseLong(id.trim())); } catch (NumberFormatException ignored) { }
            }
        }
        if (targets.isEmpty()) return;
        mapper.update(null, Wrappers.<Notification>lambdaUpdate()
                .eq(Notification::getUserId, userId)
                .in(Notification::getNotificationId, targets)
                .isNull(Notification::getReadAt)
                .set(Notification::getReadAt, now));
    }

    @Transactional(readOnly = true)
    public int unreadCount(Long userId) {
        if (userId == null) return 0;
        Long n = mapper.selectCount(Wrappers.<Notification>lambdaQuery()
                .eq(Notification::getUserId, userId)
                .isNull(Notification::getReadAt));
        return n == null ? 0 : (int) (long) n;
    }

    private static String line(Notification n) {
        return (n.getCreatedAt() == null ? "" : n.getCreatedAt().format(FMT))
                + " | " + n.getEventType() + " | " + n.getContent();
    }

    private static NotifyView view(Notification n, String raw) {
        NotifyView v = new NotifyView();
        v.setRaw(raw);
        v.setId(String.valueOf(n.getNotificationId()));
        v.setEventType(n.getEventType());
        v.setTitle(titleOf(n.getEventType()));
        v.setCategory(categoryOf(n.getEventType()));
        v.setContent(n.getContent());
        v.setTime(n.getCreatedAt() == null ? "" : n.getCreatedAt().format(FMT));
        v.setRead(n.getReadAt() != null);
        return v;
    }

    /** 事件码 → 中文标题；未知事件不隐藏，用通用标题兜底，避免消息凭空消失。 */
    private static String titleOf(String type) {
        return switch (type == null ? "" : type) {
            case "RELATION_APPLY" -> "绑定申请";
            case "RELATION_CONFIRM" -> "绑定确认";
            case "RELATION_REJECT" -> "申请被拒绝或撤回";
            case "RELATION_PAUSE" -> "关系暂停";
            case "RELATION_RESUME" -> "关系恢复";
            case "RELATION_UNBIND" -> "关系解除";
            case "GRANT_CHANGE" -> "授权变更";
            case "GRANT_RENEW" -> "续约授权确认";
            case "GRANT_EXPIRE" -> "授权即将到期";
            case "PLAN_DISPATCH" -> "新训练计划";
            case "PLAN_VERSION" -> "计划新版本";
            case "PLAN_END" -> "计划周期结束";
            case "SCHEDULE_ACK" -> "计划接收提醒";
            case "SCHEDULE_ADJUST" -> "调休申请与审批";
            case "TRAIN_REMIND" -> "训练提醒";
            case "CHECKIN" -> "打卡记录";
            case "REVIEW_READY" -> "阶段复盘";
            case "COACH_NOTE" -> "教练批注";
            case "SELF_REPORT" -> "学员反馈";
            case "TRAIN_FEEDBACK" -> "训练后反馈";
            case "TRAIN_FEEDBACK_REPLY" -> "教练回复训练反馈";
            case "FEEDBACK", "QUESTION", "REPLY" -> "点评与问答";
            case "COACH_REMIND" -> "教练跟进提醒";
            case "EVALUATION" -> "学员评价";
            case "ANNOUNCEMENT" -> "系统公告";
            default -> "系统消息";
        };
    }

    /** 大类用于前端分组与筛选。 */
    private static String categoryOf(String type) {
        String t = type == null ? "" : type;
        if (t.startsWith("RELATION") || t.startsWith("GRANT")) return "RELATION";
        if (t.startsWith("PLAN") || t.startsWith("SCHEDULE_") || t.equals("TRAIN_REMIND")
                || t.equals("COACH_REMIND")) return "PLAN";
        if (t.equals("CHECKIN")) return "CHECKIN";
        if (t.equals("REVIEW_READY") || t.equals("COACH_NOTE") || t.equals("SELF_REPORT")) return "REVIEW";
        if (t.equals("TRAIN_FEEDBACK") || t.equals("TRAIN_FEEDBACK_REPLY")) return "FEEDBACK";
        if (t.equals("FEEDBACK") || t.equals("QUESTION") || t.equals("REPLY") || t.equals("EVALUATION")) return "FEEDBACK";
        return "SYSTEM";
    }
}
