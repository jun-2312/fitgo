package com.gs.fitgo.common.api.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** 共享契约 DTO（概要设计 5.2），字段与 frontend/src/types/dto.ts 逐项对应。 */
public class CoachView {

    public Long coachId;
    public String certNo;
    public String specialty;
    public String serviceStatus;
    public Integer activeStudentCnt;
    public String displayName;
    /** 以下为教练个人中心维护、对学员公开的画像字段（手机号/密码等隐私绝不外泄）。 */
    public Integer yearsOfExp;
    public String intro;
    /** 头像的带时效签名地址；未设置头像为空串，前端降级为姓名首字。 */
    public String avatarUrl;
    public List<String> specialtyTags;
    public List<String> audienceTags;
    /** 学员评价平均分（1-5，保留 1 位小数）；暂无评价为空。 */
    public java.math.BigDecimal rating;
    /** 评价条数。 */
    public Integer ratingCount;

    public java.math.BigDecimal getRating() { return rating; }
    public void setRating(java.math.BigDecimal v) { this.rating = v; }
    public Integer getRatingCount() { return ratingCount; }
    public void setRatingCount(Integer v) { this.ratingCount = v; }
    public Long getCoachId() { return coachId; }
    public void setCoachId(Long coachId) { this.coachId = coachId; }
    public String getCertNo() { return certNo; }
    public void setCertNo(String certNo) { this.certNo = certNo; }
    public String getSpecialty() { return specialty; }
    public void setSpecialty(String specialty) { this.specialty = specialty; }
    public String getServiceStatus() { return serviceStatus; }
    public void setServiceStatus(String serviceStatus) { this.serviceStatus = serviceStatus; }
    public Integer getActiveStudentCnt() { return activeStudentCnt; }
    public void setActiveStudentCnt(Integer activeStudentCnt) { this.activeStudentCnt = activeStudentCnt; }
    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }
    public Integer getYearsOfExp() { return yearsOfExp; }
    public void setYearsOfExp(Integer v) { this.yearsOfExp = v; }
    public String getIntro() { return intro; }
    public void setIntro(String v) { this.intro = v; }
    public String getAvatarUrl() { return avatarUrl; }
    public void setAvatarUrl(String v) { this.avatarUrl = v; }
    public List<String> getSpecialtyTags() { return specialtyTags; }
    public void setSpecialtyTags(List<String> v) { this.specialtyTags = v; }
    public List<String> getAudienceTags() { return audienceTags; }
    public void setAudienceTags(List<String> v) { this.audienceTags = v; }
}
