package com.gs.fitgo.common.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/** DT-14 审计日志实体，M-09 唯一写入模块；仅元数据，前后值一律脱敏（IDX-07）。 */
@TableName("t_audit_log")
public class AuditLog {
    @TableId(value = "log_id", type = IdType.INPUT)
    private Long logId;
    @TableField("operator_id") private Long operatorId;
    @TableField("operator_role") private String operatorRole;
    @TableField("action_type") private String actionType;
    @TableField("target_type") private String targetType;
    @TableField("target_id") private Long targetId;
    @TableField("before_value") private String beforeValue;
    @TableField("after_value") private String afterValue;
    @TableField("trace_id") private String traceId;
    @TableField("created_at") private LocalDateTime createdAt;
    @TableField("updated_at") private LocalDateTime updatedAt;

    public Long getLogId() { return logId; }
    public void setLogId(Long v) { logId = v; }
    public Long getOperatorId() { return operatorId; }
    public void setOperatorId(Long v) { operatorId = v; }
    public String getOperatorRole() { return operatorRole; }
    public void setOperatorRole(String v) { operatorRole = v; }
    public String getActionType() { return actionType; }
    public void setActionType(String v) { actionType = v; }
    public String getTargetType() { return targetType; }
    public void setTargetType(String v) { targetType = v; }
    public Long getTargetId() { return targetId; }
    public void setTargetId(Long v) { targetId = v; }
    public String getBeforeValue() { return beforeValue; }
    public void setBeforeValue(String v) { beforeValue = v; }
    public String getAfterValue() { return afterValue; }
    public void setAfterValue(String v) { afterValue = v; }
    public String getTraceId() { return traceId; }
    public void setTraceId(String v) { traceId = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime v) { createdAt = v; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime v) { updatedAt = v; }
}
