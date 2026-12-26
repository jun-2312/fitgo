package com.gs.fitgo.common.event;

/** 打卡提交通知事件：驱动汇总快照与教练端同步（≤5 s）。 */
public class CheckinSubmittedEvent extends DomainEvent {
    private final Long sessionId;
    private final Long studentId;

    public CheckinSubmittedEvent(Long sessionId, Long studentId) {
        this.sessionId = sessionId;
        this.studentId = studentId;
    }

    public Long getSessionId() { return sessionId; }
    public Long getStudentId() { return studentId; }
}
