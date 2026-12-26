package com.gs.fitgo.common.api.dto;

/** 个人中心修改密码：需校验原密码，新密码 8-64 位（BCrypt 落库，不存明文）。 */
public class ChangePasswordDTO {
    public String oldPassword;
    public String newPassword;

    public String getOldPassword() { return oldPassword; }
    public void setOldPassword(String oldPassword) { this.oldPassword = oldPassword; }
    public String getNewPassword() { return newPassword; }
    public void setNewPassword(String newPassword) { this.newPassword = newPassword; }
}
