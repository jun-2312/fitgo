package com.gs.fitgo.relation.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/** 关系暂停区间：暂停（RS_04→RS_05）写一行，恢复/解绑时补 pause_end。复盘按此剔除暂停期日课。 */
@TableName("t_relation_pause")
public class RelationPause {

    @TableId(value = "pause_id", type = IdType.INPUT)
    private Long pauseId;
    @TableField("relation_id")
    private Long relationId;
    @TableField("pause_start")
    private LocalDateTime pauseStart;
    @TableField("pause_end")
    private LocalDateTime pauseEnd;
    @TableField("operator_id")
    private Long operatorId;
    @TableField("created_at")
    private LocalDateTime createdAt;
    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getPauseId() { return pauseId; }
    public void setPauseId(Long v) { this.pauseId = v; }
    public Long getRelationId() { return relationId; }
    public void setRelationId(Long v) { this.relationId = v; }
    public LocalDateTime getPauseStart() { return pauseStart; }
    public void setPauseStart(LocalDateTime v) { this.pauseStart = v; }
    public LocalDateTime getPauseEnd() { return pauseEnd; }
    public void setPauseEnd(LocalDateTime v) { this.pauseEnd = v; }
    public Long getOperatorId() { return operatorId; }
    public void setOperatorId(Long v) { this.operatorId = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime v) { this.updatedAt = v; }
}
