package com.gs.fitgo.review.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/** 周期复盘结论（t_review_conclusion）：按「关系 + 周期号」存档，续约后不覆盖上一期。 */
@TableName("t_review_conclusion")
public class ReviewConclusion {
    @TableId(value = "conclusion_id", type = IdType.INPUT)
    private Long conclusionId;
    @TableField("relation_id")
    private Long relationId;
    @TableField("cycle_no")
    private Integer cycleNo;
    @TableField("coach_id")
    private Long coachId;
    @TableField("content")
    private String content;
    @TableField("created_at")
    private LocalDateTime createdAt;
    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getConclusionId() { return conclusionId; }
    public void setConclusionId(Long v) { this.conclusionId = v; }
    public Long getRelationId() { return relationId; }
    public void setRelationId(Long v) { this.relationId = v; }
    public Integer getCycleNo() { return cycleNo; }
    public void setCycleNo(Integer v) { this.cycleNo = v; }
    public Long getCoachId() { return coachId; }
    public void setCoachId(Long v) { this.coachId = v; }
    public String getContent() { return content; }
    public void setContent(String v) { this.content = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime v) { this.updatedAt = v; }
}
