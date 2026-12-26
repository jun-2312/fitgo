package com.gs.fitgo.review.application;

import com.gs.fitgo.common.api.dto.EvaluationDTO;
import com.gs.fitgo.common.api.dto.ReviewDTO;

/** M-07 写操作唯一入口：复盘结论 T-07 与评价教练（结论存 Redis，不新增业务表）。 */
public interface ReviewCommandService {
    void conclude(Long cycleId, Long coachId, ReviewDTO dto);
    void evaluate(Long studentId, EvaluationDTO dto);
}
