package com.gs.fitgo.common.api.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** 共享契约 DTO（概要设计 5.2），字段与 frontend/src/types/dto.ts 逐项对应。 */
public class RelationApplyDTO {

    public Long coachId;
    public Long studentId;
    public String sourceType;

    public Long getCoachId() { return coachId; }
    public void setCoachId(Long coachId) { this.coachId = coachId; }
    public Long getStudentId() { return studentId; }
    public void setStudentId(Long studentId) { this.studentId = studentId; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
}
