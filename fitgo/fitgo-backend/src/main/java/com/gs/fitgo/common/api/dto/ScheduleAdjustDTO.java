package com.gs.fitgo.common.api.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 调休申请的请求与视图 DTO（学员申请 → 教练审批）。 */
public final class ScheduleAdjustDTO {

    private ScheduleAdjustDTO() {}

    public static class Apply {
        private LocalDate fromDate;
        private LocalDate toDate;
        private String reason;

        public LocalDate getFromDate() { return fromDate; }
        public void setFromDate(LocalDate v) { this.fromDate = v; }
        public LocalDate getToDate() { return toDate; }
        public void setToDate(LocalDate v) { this.toDate = v; }
        public String getReason() { return reason; }
        public void setReason(String v) { this.reason = v; }
    }

    public static class Review {
        private Boolean approve;
        private String reason;

        public Boolean getApprove() { return approve; }
        public void setApprove(Boolean v) { this.approve = v; }
        public String getReason() { return reason; }
        public void setReason(String v) { this.reason = v; }
    }

    public static class View {
        private Long adjustId;
        private Long relationId;
        private Long studentId;
        private String studentName;
        private Long coachId;
        private String fromDate;
        private String toDate;
        private String reason;
        private String status;
        private String rejectReason;
        private String createdAt;
        private String handledAt;
        /** APPROVED 时记录实际执行方式：MOVE 单向改期 / SWAP 两日互换。 */
        private String appliedAs;

        public Long getAdjustId() { return adjustId; }
        public void setAdjustId(Long v) { this.adjustId = v; }
        public Long getRelationId() { return relationId; }
        public void setRelationId(Long v) { this.relationId = v; }
        public Long getStudentId() { return studentId; }
        public void setStudentId(Long v) { this.studentId = v; }
        public String getStudentName() { return studentName; }
        public void setStudentName(String v) { this.studentName = v; }
        public Long getCoachId() { return coachId; }
        public void setCoachId(Long v) { this.coachId = v; }
        public String getFromDate() { return fromDate; }
        public void setFromDate(String v) { this.fromDate = v; }
        public String getToDate() { return toDate; }
        public void setToDate(String v) { this.toDate = v; }
        public String getReason() { return reason; }
        public void setReason(String v) { this.reason = v; }
        public String getStatus() { return status; }
        public void setStatus(String v) { this.status = v; }
        public String getRejectReason() { return rejectReason; }
        public void setRejectReason(String v) { this.rejectReason = v; }
        public String getCreatedAt() { return createdAt; }
        public void setCreatedAt(String v) { this.createdAt = v; }
        public String getHandledAt() { return handledAt; }
        public void setHandledAt(String v) { this.handledAt = v; }
        public String getAppliedAs() { return appliedAs; }
        public void setAppliedAs(String v) { this.appliedAs = v; }
    }
}
