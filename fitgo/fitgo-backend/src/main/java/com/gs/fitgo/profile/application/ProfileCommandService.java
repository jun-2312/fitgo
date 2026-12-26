package com.gs.fitgo.profile.application;

import com.gs.fitgo.common.api.dto.MeasurementDTO;
import java.util.Map;

/** M-02 写操作唯一入口：API-04 体测记录、画像版本与目标基线同事务。 */
public interface ProfileCommandService {
    Map<String, Object> submitMeasurements(Long studentId, MeasurementDTO dto);
}
