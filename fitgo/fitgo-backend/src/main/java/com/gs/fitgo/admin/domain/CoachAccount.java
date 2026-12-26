package com.gs.fitgo.admin.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** DT-04 认证教练与资质状态；写入模块 M-08，容量 C3 由本模块维护。 */
@TableName("t_coach")
public class CoachAccount {

    @TableId(value = "coach_id", type = IdType.INPUT)
    private Long coachId;
    @TableField("phone")
    private String phone;
    @TableField("phone_digest")
    private String phoneDigest;
    @TableField("password_hash")
    private String passwordHash;
    @TableField("cert_no")
    private String certNo;
    @TableField("display_name")
    private String displayName;
    @TableField("cert_status")
    private String certStatus;
    @TableField("specialty")
    private String specialty;
    @TableField("intro")
    private String intro;
    @TableField("avatar_key")
    private String avatarKey;
    @TableField("years_of_exp")
    private Integer yearsOfExp;
    @TableField("specialty_tags")
    private String specialtyTags;
    @TableField("audience_tags")
    private String audienceTags;
    @TableField("active_student_cnt")
    private Integer activeStudentCnt;
    @TableField("service_status")
    private String serviceStatus;
    @TableField("created_at")
    private LocalDateTime createdAt;
    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getCoachId() { return coachId; }
    public void setCoachId(Long v) { this.coachId = v; }
    public String getPhone() { return phone; }
    public void setPhone(String v) { this.phone = v; }
    public String getPhoneDigest() { return phoneDigest; }
    public void setPhoneDigest(String v) { this.phoneDigest = v; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String v) { this.passwordHash = v; }
    public String getCertNo() { return certNo; }
    public void setCertNo(String v) { this.certNo = v; }
    public String getDisplayName() { return displayName; }
    public void setDisplayName(String v) { this.displayName = v; }
    public String getCertStatus() { return certStatus; }
    public void setCertStatus(String v) { this.certStatus = v; }
    public String getSpecialty() { return specialty; }
    public void setSpecialty(String v) { this.specialty = v; }
    public String getIntro() { return intro; }
    public void setIntro(String v) { this.intro = v; }
    public String getAvatarKey() { return avatarKey; }
    public void setAvatarKey(String v) { this.avatarKey = v; }
    public Integer getYearsOfExp() { return yearsOfExp; }
    public void setYearsOfExp(Integer v) { this.yearsOfExp = v; }
    public String getSpecialtyTags() { return specialtyTags; }
    public void setSpecialtyTags(String v) { this.specialtyTags = v; }
    public String getAudienceTags() { return audienceTags; }
    public void setAudienceTags(String v) { this.audienceTags = v; }
    public Integer getActiveStudentCnt() { return activeStudentCnt; }
    public void setActiveStudentCnt(Integer v) { this.activeStudentCnt = v; }
    public String getServiceStatus() { return serviceStatus; }
    public void setServiceStatus(String v) { this.serviceStatus = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime v) { this.updatedAt = v; }
}
