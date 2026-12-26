package com.gs.fitgo.common.api.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** 共享契约 DTO（概要设计 5.2），字段与 frontend/src/types/dto.ts 逐项对应。 */
public class ReviewDTO {

    public String conclusion;
    public Integer nextCycleWeeks;

    public String getConclusion() { return conclusion; }
    public void setConclusion(String conclusion) { this.conclusion = conclusion; }
    public Integer getNextCycleWeeks() { return nextCycleWeeks; }
    public void setNextCycleWeeks(Integer nextCycleWeeks) { this.nextCycleWeeks = nextCycleWeeks; }
}
