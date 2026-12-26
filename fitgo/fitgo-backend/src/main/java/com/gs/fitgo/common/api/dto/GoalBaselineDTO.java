package com.gs.fitgo.common.api.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** 共享契约 DTO（概要设计 5.2），字段与 frontend/src/types/dto.ts 逐项对应。 */
public class GoalBaselineDTO {

    public String goalType;
    public BigDecimal targetValue;
    public Integer expectedWeeks;
    public String baselineAt;

    public String getGoalType() { return goalType; }
    public void setGoalType(String goalType) { this.goalType = goalType; }
    public BigDecimal getTargetValue() { return targetValue; }
    public void setTargetValue(BigDecimal targetValue) { this.targetValue = targetValue; }
    public Integer getExpectedWeeks() { return expectedWeeks; }
    public void setExpectedWeeks(Integer expectedWeeks) { this.expectedWeeks = expectedWeeks; }
    public String getBaselineAt() { return baselineAt; }
    public void setBaselineAt(String baselineAt) { this.baselineAt = baselineAt; }
}
