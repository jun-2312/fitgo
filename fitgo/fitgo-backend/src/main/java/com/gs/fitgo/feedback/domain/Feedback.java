package com.gs.fitgo.feedback.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** DT-13 点评、督促、提问与回复；内容不含个人敏感明细。 */
@TableName("t_feedback")
public class Feedback {

    @TableId(value = "feedback_id", type = IdType.INPUT)
    private Long feedbackId;
    @TableField("relation_id")
    private Long relationId;
    @TableField("sender_role")
    private String senderRole;
    @TableField("ref_type")
    private String refType;
    @TableField("ref_id")
    private Long refId;
    @TableField("msg_type")
    private String msgType;
    @TableField("content")
    private String content;
    @TableField("created_at")
    private LocalDateTime createdAt;
    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getFeedbackId() { return feedbackId; }
    public void setFeedbackId(Long v) { this.feedbackId = v; }
    public Long getRelationId() { return relationId; }
    public void setRelationId(Long v) { this.relationId = v; }
    public String getSenderRole() { return senderRole; }
    public void setSenderRole(String v) { this.senderRole = v; }
    public String getRefType() { return refType; }
    public void setRefType(String v) { this.refType = v; }
    public Long getRefId() { return refId; }
    public void setRefId(Long v) { this.refId = v; }
    public String getMsgType() { return msgType; }
    public void setMsgType(String v) { this.msgType = v; }
    public String getContent() { return content; }
    public void setContent(String v) { this.content = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime v) { this.updatedAt = v; }
}
