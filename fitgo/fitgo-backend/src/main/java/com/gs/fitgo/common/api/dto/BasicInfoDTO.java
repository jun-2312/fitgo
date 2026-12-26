package com.gs.fitgo.common.api.dto;

/**
 * 学员个人信息（姓名 / 性别 / 出生日期）。
 * 年龄不落库：由 birthDate 实时计算，避免「填一次就永远 25 岁」。
 */
public class BasicInfoDTO {

    public String realName;
    public String gender;
    /** yyyy-MM-dd；允许为空 */
    public String birthDate;
    /** 只读：服务端按 birthDate 计算的周岁 */
    public Integer age;
    /** 只读：学员昵称，未填姓名时用于展示 */
    public String nickname;
    public String studentId;
    /** 只读：头像对象 key（未设置为空） */
    public String avatarKey;
    /** 只读：带时效签名的头像地址（未设置为空串） */
    public String avatarUrl;

    public String getRealName() { return realName; }
    public void setRealName(String realName) { this.realName = realName; }
    public String getGender() { return gender; }
    public void setGender(String gender) { this.gender = gender; }
    public String getBirthDate() { return birthDate; }
    public void setBirthDate(String birthDate) { this.birthDate = birthDate; }
    public Integer getAge() { return age; }
    public void setAge(Integer age) { this.age = age; }
    public String getNickname() { return nickname; }
    public void setNickname(String nickname) { this.nickname = nickname; }
    public String getStudentId() { return studentId; }
    public void setStudentId(String studentId) { this.studentId = studentId; }
    public String getAvatarKey() { return avatarKey; }
    public void setAvatarKey(String v) { this.avatarKey = v; }
    public String getAvatarUrl() { return avatarUrl; }
    public void setAvatarUrl(String v) { this.avatarUrl = v; }
}
