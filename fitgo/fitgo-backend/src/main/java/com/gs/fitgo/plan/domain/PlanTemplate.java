package com.gs.fitgo.plan.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/** 教练计划模板：把常用周计划存为模板，一键套用到新学员（自动按周展开为草稿）。 */
@TableName("t_plan_template")
public class PlanTemplate {

    @TableId(value = "template_id", type = IdType.INPUT)
    private Long templateId;
    @TableField("coach_id")
    private Long coachId;
    @TableField("name")
    private String name;
    @TableField("note")
    private String note;
    @TableField("total_weeks")
    private Integer totalWeeks;
    @TableField("weekly_days")
    private Integer weeklyDays;
    @TableField("split_pattern")
    private String splitPattern;
    /** 按周内容快照（PlanWeekDTO 列表 JSON）。 */
    @TableField("content_json")
    private String contentJson;
    @TableField("created_at")
    private LocalDateTime createdAt;
    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getTemplateId() { return templateId; }
    public void setTemplateId(Long v) { this.templateId = v; }
    public Long getCoachId() { return coachId; }
    public void setCoachId(Long v) { this.coachId = v; }
    public String getName() { return name; }
    public void setName(String v) { this.name = v; }
    public String getNote() { return note; }
    public void setNote(String v) { this.note = v; }
    public Integer getTotalWeeks() { return totalWeeks; }
    public void setTotalWeeks(Integer v) { this.totalWeeks = v; }
    public Integer getWeeklyDays() { return weeklyDays; }
    public void setWeeklyDays(Integer v) { this.weeklyDays = v; }
    public String getSplitPattern() { return splitPattern; }
    public void setSplitPattern(String v) { this.splitPattern = v; }
    public String getContentJson() { return contentJson; }
    public void setContentJson(String v) { this.contentJson = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime v) { this.updatedAt = v; }
}
