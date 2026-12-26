package com.gs.fitgo.common.api.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** 共享契约 DTO（概要设计 5.2），字段与 frontend/src/types/dto.ts 逐项对应。 */
public class CheckinSubmitDTO {

    public Long scheduleId;
    public String idempotencyKey;
    public java.util.List<CheckinSetDTO> sets;
    /** 本次训练总时长（分钟，1-600），可选；用于核对训练密度与是否超量。 */
    public Integer durationMin;

    public Integer getDurationMin() { return durationMin; }
    public void setDurationMin(Integer v) { this.durationMin = v; }

    public Long getScheduleId() { return scheduleId; }
    public void setScheduleId(Long scheduleId) { this.scheduleId = scheduleId; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }
    public java.util.List<CheckinSetDTO> getSets() { return sets; }
    public void setSets(java.util.List<CheckinSetDTO> sets) { this.sets = sets; }
}
