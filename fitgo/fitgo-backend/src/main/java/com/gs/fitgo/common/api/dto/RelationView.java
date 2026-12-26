package com.gs.fitgo.common.api.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** 共享契约 DTO（概要设计 5.2），字段与 frontend/src/types/dto.ts 逐项对应。 */
public class RelationView {

    public Long relationId;
    public Long studentId;
    public Long coachId;
    public String relationStatus;
    public String sourceType;
    public Integer cycleNo;
    public String startedAt;
    public String endedAt;
    public String endReason;
    /** 关系创建（申请发出）时间，供教练端展示待确认申请。 */
    public String createdAt;
    /** 学员展示名（昵称），供教练端按姓名识别学员；不返回手机号。 */
    public String studentName;
    /** 学员脱敏手机号，用于教练端下拉消歧；未绑定实体号时为 null。 */
    public String studentPhoneMasked;
    /** 学员头像的带时效签名地址（未设置为空串），供教练端展示。 */
    public String studentAvatarUrl;
    /** 当前关系是否已开启 PROFILE_BODY 画像授权，供教练端标记可查看学员。 */
    public Boolean profileGranted;
    /** 阶段报告是否已授权（教练端据此决定"看报告"是否可点）。 */
    public Boolean reportGranted;
    /** 最近一次有效打卡日期（yyyy-MM-dd），低敏，用于教练端判断"最近有没有练"。 */
    public String lastCheckinDate;
    /** 今日是否已打卡（有记录即 true），不涉及重量次数。 */
    public Boolean todayCheckedIn;

    public Long getRelationId() { return relationId; }
    public void setRelationId(Long relationId) { this.relationId = relationId; }
    public Long getStudentId() { return studentId; }
    public void setStudentId(Long studentId) { this.studentId = studentId; }
    public Long getCoachId() { return coachId; }
    public void setCoachId(Long coachId) { this.coachId = coachId; }
    public String getRelationStatus() { return relationStatus; }
    public void setRelationStatus(String relationStatus) { this.relationStatus = relationStatus; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public Integer getCycleNo() { return cycleNo; }
    public void setCycleNo(Integer cycleNo) { this.cycleNo = cycleNo; }
    public String getStartedAt() { return startedAt; }
    public void setStartedAt(String startedAt) { this.startedAt = startedAt; }
    public String getEndedAt() { return endedAt; }
    public void setEndedAt(String endedAt) { this.endedAt = endedAt; }
    public String getEndReason() { return endReason; }
    public void setEndReason(String endReason) { this.endReason = endReason; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getStudentName() { return studentName; }
    public void setStudentName(String studentName) { this.studentName = studentName; }
    public String getStudentPhoneMasked() { return studentPhoneMasked; }
    public void setStudentPhoneMasked(String v) { this.studentPhoneMasked = v; }
    public String getStudentAvatarUrl() { return studentAvatarUrl; }
    public void setStudentAvatarUrl(String v) { this.studentAvatarUrl = v; }
    public Boolean getProfileGranted() { return profileGranted; }
    public void setProfileGranted(Boolean profileGranted) { this.profileGranted = profileGranted; }
    public Boolean getReportGranted() { return reportGranted; }
    public void setReportGranted(Boolean v) { this.reportGranted = v; }
    public String getLastCheckinDate() { return lastCheckinDate; }
    public void setLastCheckinDate(String v) { this.lastCheckinDate = v; }
    public Boolean getTodayCheckedIn() { return todayCheckedIn; }
    public void setTodayCheckedIn(Boolean v) { this.todayCheckedIn = v; }
}
