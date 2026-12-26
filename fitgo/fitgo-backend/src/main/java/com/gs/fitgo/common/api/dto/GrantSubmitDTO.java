package com.gs.fitgo.common.api.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** 共享契约 DTO（概要设计 5.2），字段与 frontend/src/types/dto.ts 逐项对应。 */
public class GrantSubmitDTO {

    public java.util.List<GrantItemDTO> grants;

    public java.util.List<GrantItemDTO> getGrants() { return grants; }
    public void setGrants(java.util.List<GrantItemDTO> grants) { this.grants = grants; }
}
