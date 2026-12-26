package com.gs.fitgo.relation.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** DT-06 四类数据授权项，默认全关、逐项同意、无一键全选；C2 判定依据。 */
@TableName("t_data_grant")
public class DataGrant {

    @TableId(value = "grant_id", type = IdType.INPUT)
    private Long grantId;
    @TableField("relation_id")
    private Long relationId;
    @TableField("grant_type")
    private String grantType;
    @TableField("is_granted")
    private Integer isGranted;
    @TableField("consent_text_ver")
    private String consentTextVer;
    @TableField("granted_at")
    private LocalDateTime grantedAt;
    @TableField("valid_until")
    private LocalDateTime validUntil;
    @TableField("consent_digest")
    private String consentDigest;
    @TableField("revoked_at")
    private LocalDateTime revokedAt;
    @TableField("operator_id")
    private Long operatorId;
    @TableField("created_at")
    private LocalDateTime createdAt;
    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getGrantId() { return grantId; }
    public void setGrantId(Long v) { this.grantId = v; }
    public Long getRelationId() { return relationId; }
    public void setRelationId(Long v) { this.relationId = v; }
    public String getGrantType() { return grantType; }
    public void setGrantType(String v) { this.grantType = v; }
    public Integer getIsGranted() { return isGranted; }
    public void setIsGranted(Integer v) { this.isGranted = v; }
    public String getConsentTextVer() { return consentTextVer; }
    public void setConsentTextVer(String v) { this.consentTextVer = v; }
    public LocalDateTime getGrantedAt() { return grantedAt; }
    public void setGrantedAt(LocalDateTime v) { this.grantedAt = v; }
    public LocalDateTime getValidUntil() { return validUntil; }
    public void setValidUntil(LocalDateTime v) { this.validUntil = v; }
    public String getConsentDigest() { return consentDigest; }
    public void setConsentDigest(String v) { this.consentDigest = v; }
    public LocalDateTime getRevokedAt() { return revokedAt; }
    public void setRevokedAt(LocalDateTime v) { this.revokedAt = v; }
    public Long getOperatorId() { return operatorId; }
    public void setOperatorId(Long v) { this.operatorId = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime v) { this.updatedAt = v; }
}
