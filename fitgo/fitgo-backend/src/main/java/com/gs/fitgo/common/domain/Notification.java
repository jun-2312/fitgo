package com.gs.fitgo.common.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/** 站内消息（t_notification）：原 Redis 列表 30 天 / 100 条且重启即丢，改为落库持久化并按人记已读时间。 */
@TableName("t_notification")
public class Notification {
    @TableId(value = "notification_id", type = IdType.INPUT)
    private Long notificationId;
    @TableField("user_id")
    private Long userId;
    @TableField("event_type")
    private String eventType;
    @TableField("content")
    private String content;
    @TableField("read_at")
    private LocalDateTime readAt;
    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getNotificationId() { return notificationId; }
    public void setNotificationId(Long v) { this.notificationId = v; }
    public Long getUserId() { return userId; }
    public void setUserId(Long v) { this.userId = v; }
    public String getEventType() { return eventType; }
    public void setEventType(String v) { this.eventType = v; }
    public String getContent() { return content; }
    public void setContent(String v) { this.content = v; }
    public LocalDateTime getReadAt() { return readAt; }
    public void setReadAt(LocalDateTime v) { this.readAt = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
}
