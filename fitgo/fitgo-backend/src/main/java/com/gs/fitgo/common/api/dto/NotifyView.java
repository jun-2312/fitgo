package com.gs.fitgo.common.api.dto;

/**
 * 站内消息的结构化视图。Redis 里存的是纯文本行，这里解析成前端可分组展示的字段。
 * 保留 raw 以便调试；前端只展示 title/content/time/category。
 */
public class NotifyView {
    /** 原始行：yyyy-MM-dd HH:mm:ss | EVENT_TYPE | 内容 */
    public String raw;
    /** 事件码，如 RELATION_APPLY / COACH_NOTE */
    public String eventType;
    /** 中文标题，按事件码映射 */
    public String title;
    /** 大类：RELATION / PLAN / CHECKIN / REVIEW / FEEDBACK / SYSTEM */
    public String category;
    /** 消息正文 */
    public String content;
    /** 展示用时间（原样保留 yyyy-MM-dd HH:mm:ss） */
    public String time;
    /** 消息稳定标识（原始行 SHA-256 前 16 位），前端标记已读时回传 */
    public String id;
    /** 是否已读（按人记录在 Redis 已读集合中） */
    public Boolean read;

    public String getRaw() { return raw; }
    public void setRaw(String v) { this.raw = v; }
    public String getEventType() { return eventType; }
    public void setEventType(String v) { this.eventType = v; }
    public String getTitle() { return title; }
    public void setTitle(String v) { this.title = v; }
    public String getCategory() { return category; }
    public void setCategory(String v) { this.category = v; }
    public String getContent() { return content; }
    public void setContent(String v) { this.content = v; }
    public String getTime() { return time; }
    public void setTime(String v) { this.time = v; }
    public String getId() { return id; }
    public void setId(String v) { this.id = v; }
    public Boolean getRead() { return read; }
    public void setRead(Boolean v) { this.read = v; }
}
