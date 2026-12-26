package com.gs.fitgo.common.api.dto;

import java.util.List;

/**
 * 教练个人中心视图（GET/PUT /api/v1/coach/profile）。
 * 只返回教练本人可见的字段：手机号脱敏，不返回 password_hash / phone。
 */
public class CoachProfileView {

    public Long coachId;
    public String displayName;
    public String phoneMasked;
    public String certNo;
    public String certStatus;
    public String serviceStatus;
    public Integer activeStudentCnt;
    /** 展示用擅长方向，由 specialtyTags 拼接，兼容旧数据 */
    public String specialty;
    public Integer yearsOfExp;
    public String intro;
    public String avatarKey;
    public String avatarUrl;
    public List<String> specialtyTags;
    public List<String> audienceTags;
    public String updatedAt;

    public Long getCoachId() { return coachId; }
    public void setCoachId(Long v) { this.coachId = v; }
    public String getDisplayName() { return displayName; }
    public void setDisplayName(String v) { this.displayName = v; }
    public String getPhoneMasked() { return phoneMasked; }
    public void setPhoneMasked(String v) { this.phoneMasked = v; }
    public String getCertNo() { return certNo; }
    public void setCertNo(String v) { this.certNo = v; }
    public String getCertStatus() { return certStatus; }
    public void setCertStatus(String v) { this.certStatus = v; }
    public String getServiceStatus() { return serviceStatus; }
    public void setServiceStatus(String v) { this.serviceStatus = v; }
    public Integer getActiveStudentCnt() { return activeStudentCnt; }
    public void setActiveStudentCnt(Integer v) { this.activeStudentCnt = v; }
    public String getSpecialty() { return specialty; }
    public void setSpecialty(String v) { this.specialty = v; }
    public Integer getYearsOfExp() { return yearsOfExp; }
    public void setYearsOfExp(Integer v) { this.yearsOfExp = v; }
    public String getIntro() { return intro; }
    public void setIntro(String v) { this.intro = v; }
    public String getAvatarKey() { return avatarKey; }
    public void setAvatarKey(String v) { this.avatarKey = v; }
    public String getAvatarUrl() { return avatarUrl; }
    public void setAvatarUrl(String v) { this.avatarUrl = v; }
    public List<String> getSpecialtyTags() { return specialtyTags; }
    public void setSpecialtyTags(List<String> v) { this.specialtyTags = v; }
    public List<String> getAudienceTags() { return audienceTags; }
    public void setAudienceTags(List<String> v) { this.audienceTags = v; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String v) { this.updatedAt = v; }
}
