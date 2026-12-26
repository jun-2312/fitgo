package com.gs.fitgo.common.api.dto;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 计划参数建议（教练决策辅助，不是自动处方）：
 * 系统按训练基础、频率、关节限制给出块长与减载参数，教练可全部改写后再铺开计划。
 */
public class PlanAdviceDTO {

    public Long studentId;
    public String levelTag;
    /** 判断依据的一句话说明，如「系统训练 14 个月 · 每周 4 练」。 */
    public String levelBasis;
    /** 推荐块长（周）：最后一周为减载周。 */
    public Integer blockWeeks;
    /** 累积周每周强度递进（百分点）。 */
    public BigDecimal weeklyStepPct;
    /** 减载周强度相对块首的降幅（百分点）。 */
    public BigDecimal deloadIntensityDrop;
    /** 减载周减少的组数。 */
    public Integer deloadSetCut;
    /** 减载周做法说明（RIR、动作与频率不变等）。 */
    public String deloadNote;
    /** 建议训练日（1=周一…7=周日）。 */
    public List<Integer> suggestedTrainingDays = new ArrayList<>();
    /** 为什么这样推荐。 */
    public List<String> reasons = new ArrayList<>();
    /** 需要注意的点（关节、体型、目标肌群）。 */
    public List<String> cautions = new ArrayList<>();

    public Long getStudentId() { return studentId; }
    public void setStudentId(Long v) { this.studentId = v; }
    public String getLevelTag() { return levelTag; }
    public void setLevelTag(String v) { this.levelTag = v; }
    public String getLevelBasis() { return levelBasis; }
    public void setLevelBasis(String v) { this.levelBasis = v; }
    public Integer getBlockWeeks() { return blockWeeks; }
    public void setBlockWeeks(Integer v) { this.blockWeeks = v; }
    public BigDecimal getWeeklyStepPct() { return weeklyStepPct; }
    public void setWeeklyStepPct(BigDecimal v) { this.weeklyStepPct = v; }
    public BigDecimal getDeloadIntensityDrop() { return deloadIntensityDrop; }
    public void setDeloadIntensityDrop(BigDecimal v) { this.deloadIntensityDrop = v; }
    public Integer getDeloadSetCut() { return deloadSetCut; }
    public void setDeloadSetCut(Integer v) { this.deloadSetCut = v; }
    public String getDeloadNote() { return deloadNote; }
    public void setDeloadNote(String v) { this.deloadNote = v; }
    public List<Integer> getSuggestedTrainingDays() { return suggestedTrainingDays; }
    public void setSuggestedTrainingDays(List<Integer> v) { this.suggestedTrainingDays = v; }
    public List<String> getReasons() { return reasons; }
    public void setReasons(List<String> v) { this.reasons = v; }
    public List<String> getCautions() { return cautions; }
    public void setCautions(List<String> v) { this.cautions = v; }
}
