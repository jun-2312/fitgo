package com.gs.fitgo.common.api.dto;

/** FR-01 找回密码：短信验证码 + 新密码，验证码仅作辅助验证（需求变更 CHG-01）。 */
public class ResetPasswordDTO {
    public String phone;
    public String code;
    public String newPassword;

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getNewPassword() { return newPassword; }
    public void setNewPassword(String newPassword) { this.newPassword = newPassword; }
}
