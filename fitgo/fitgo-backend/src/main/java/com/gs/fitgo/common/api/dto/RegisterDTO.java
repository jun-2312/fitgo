package com.gs.fitgo.common.api.dto;

/** FR-01 首次注册：短信验证码验证手机号归属 + 自设密码（需求变更 CHG-01）。 */
public class RegisterDTO {
    public String phone;
    public String code;
    public String password;

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
}
