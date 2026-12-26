package com.gs.fitgo.common.api.dto;

import java.util.List;

/** 教练个人资料保存入参（PUT /api/v1/coach/profile）。姓名、证书号、资质状态不可自助修改。 */
public class CoachProfileDTO {

    public Integer yearsOfExp;
    public String intro;
    /** 擅长领域多选，≤6 项，去重保序 */
    public List<String> specialtyTags;
    /** 擅长人群／目标多选，≤6 项 */
    public List<String> audienceTags;

    public Integer getYearsOfExp() { return yearsOfExp; }
    public void setYearsOfExp(Integer v) { this.yearsOfExp = v; }
    public String getIntro() { return intro; }
    public void setIntro(String v) { this.intro = v; }
    public List<String> getSpecialtyTags() { return specialtyTags; }
    public void setSpecialtyTags(List<String> v) { this.specialtyTags = v; }
    public List<String> getAudienceTags() { return audienceTags; }
    public void setAudienceTags(List<String> v) { this.audienceTags = v; }
}
