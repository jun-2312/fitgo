package com.gs.fitgo.common.api.dto;

/** 教练入驻申请：短信验证码 + 自设密码 + 资质基本信息。提交后为 PENDING，待管理员审核。 */
public class CoachApplyDTO {
    public String phone;
    public String code;
    public String password;
    /** 真实姓名，用于对外展示 */
    public String displayName;
    /** 证书编号：现阶段不再要求，前端不传时落库为空串；保留字段仅兼容旧调用方 */
    public String certNo;
    /** 擅长方向（单选描述），如「减脂与体态管理」 */
    public String specialty;
    /** 从业年限，可空 */
    public Integer yearsOfExp;
    /** 个人简介，可空 */
    public String intro;

    public String getPhone() { return phone; }
    public void setPhone(String v) { this.phone = v; }
    public String getCode() { return code; }
    public void setCode(String v) { this.code = v; }
    public String getPassword() { return password; }
    public void setPassword(String v) { this.password = v; }
    public String getDisplayName() { return displayName; }
    public void setDisplayName(String v) { this.displayName = v; }
    public String getCertNo() { return certNo; }
    public void setCertNo(String v) { this.certNo = v; }
    public String getSpecialty() { return specialty; }
    public void setSpecialty(String v) { this.specialty = v; }
    public Integer getYearsOfExp() { return yearsOfExp; }
    public void setYearsOfExp(Integer v) { this.yearsOfExp = v; }
    public String getIntro() { return intro; }
    public void setIntro(String v) { this.intro = v; }
}
