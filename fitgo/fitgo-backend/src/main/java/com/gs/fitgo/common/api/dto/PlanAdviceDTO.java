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
    /** 基于历史最佳估算 1RM 的目标重量建议（仅在开启「打卡明细」授权时填充）。 */
    public List<LoadSuggestion> loadSuggestions = new ArrayList<>();
    /** 目标重量建议口径说明（或授权未开启时的提示）。 */
    public String loadNote;

    public static class LoadSuggestion {
        public String exerciseName;
        /** 估算 1RM（kg）；自重动作时为 null。 */
        public BigDecimal bestE1rmKg;
        /** 建议正式组目标重量（kg，按 70~80% 1RM 圆整到 2.5 kg）；自重动作时为 null。 */
        public BigDecimal suggestedWeightKg;
        /** 自重动作最近最佳有效次数；负重动作时为 null。 */
        public Integer bestReps;
        public String note;

        public String getExerciseName() { return exerciseName; }
        public void setExerciseName(String v) { this.exerciseName = v; }
        public BigDecimal getBestE1rmKg() { return bestE1rmKg; }
        public void setBestE1rmKg(BigDecimal v) { this.bestE1rmKg = v; }
        public BigDecimal getSuggestedWeightKg() { return suggestedWeightKg; }
        public void setSuggestedWeightKg(BigDecimal v) { this.suggestedWeightKg = v; }
        public Integer getBestReps() { return bestReps; }
        public void setBestReps(Integer v) { this.bestReps = v; }
        public String getNote() { return note; }
        public void setNote(String v) { this.note = v; }
    }

    public List<LoadSuggestion> getLoadSuggestions() { return loadSuggestions; }
    public void setLoadSuggestions(List<LoadSuggestion> v) { this.loadSuggestions = v; }
    public String getLoadNote() { return loadNote; }
    public void setLoadNote(String v) { this.loadNote = v; }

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
