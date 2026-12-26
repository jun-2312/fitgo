package com.gs.fitgo.auth.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** DT-01 学员账号：手机号 AES 加密 + SHA-256 不可逆摘要，口令 BCrypt。 */
@TableName("t_student")
public class StudentAccount {

    @TableId(value = "student_id", type = IdType.INPUT)
    private Long studentId;
    @TableField("phone")
    private String phone;
    @TableField("phone_digest")
    private String phoneDigest;
    @TableField("password_hash")
    private String passwordHash;
    @TableField("nickname")
    private String nickname;
    @TableField("real_name")
    private String realName;
    @TableField("gender")
    private String gender;
    @TableField("birth_date")
    private LocalDate birthDate;
    @TableField("avatar_key")
    private String avatarKey;
    @TableField("account_status")
    private String accountStatus;
    @TableField("created_at")
    private LocalDateTime createdAt;
    @TableField("updated_at")
    private LocalDateTime updatedAt;
    @TableField("last_login_at")
    private LocalDateTime lastLoginAt;

    public Long getStudentId() { return studentId; }
    public void setStudentId(Long v) { this.studentId = v; }
    public String getPhone() { return phone; }
    public void setPhone(String v) { this.phone = v; }
    public String getPhoneDigest() { return phoneDigest; }
    public void setPhoneDigest(String v) { this.phoneDigest = v; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String v) { this.passwordHash = v; }
    public String getNickname() { return nickname; }
    public void setNickname(String v) { this.nickname = v; }
    public String getRealName() { return realName; }
    public void setRealName(String v) { this.realName = v; }
    public String getGender() { return gender; }
    public void setGender(String v) { this.gender = v; }
    public LocalDate getBirthDate() { return birthDate; }
    public void setBirthDate(LocalDate v) { this.birthDate = v; }
    public String getAvatarKey() { return avatarKey; }
    public void setAvatarKey(String v) { this.avatarKey = v; }
    public String getAccountStatus() { return accountStatus; }
    public void setAccountStatus(String v) { this.accountStatus = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime v) { this.updatedAt = v; }
    public LocalDateTime getLastLoginAt() { return lastLoginAt; }
    public void setLastLoginAt(LocalDateTime v) { this.lastLoginAt = v; }
}
