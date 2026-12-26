package com.gs.fitgo.review.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/** 学员评价教练（t_evaluation）：按「关系 + 周期号」存档，供教练评分与管理员查看。 */
@TableName("t_evaluation")
public class Evaluation {
    @TableId(value = "evaluation_id", type = IdType.INPUT)
    private Long evaluationId;
    @TableField("relation_id")
    private Long relationId;
    @TableField("cycle_no")
    private Integer cycleNo;
    @TableField("student_id")
    private Long studentId;
    @TableField("coach_id")
    private Long coachId;
    @TableField("score")
    private Integer score;
    @TableField("content")
    private String content;
    @TableField("created_at")
    private LocalDateTime createdAt;
    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getEvaluationId() { return evaluationId; }
    public void setEvaluationId(Long v) { this.evaluationId = v; }
    public Long getRelationId() { return relationId; }
    public void setRelationId(Long v) { this.relationId = v; }
    public Integer getCycleNo() { return cycleNo; }
    public void setCycleNo(Integer v) { this.cycleNo = v; }
    public Long getStudentId() { return studentId; }
    public void setStudentId(Long v) { this.studentId = v; }
    public Long getCoachId() { return coachId; }
    public void setCoachId(Long v) { this.coachId = v; }
    public Integer getScore() { return score; }
    public void setScore(Integer v) { this.score = v; }
    public String getContent() { return content; }
    public void setContent(String v) { this.content = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime v) { this.updatedAt = v; }
}
