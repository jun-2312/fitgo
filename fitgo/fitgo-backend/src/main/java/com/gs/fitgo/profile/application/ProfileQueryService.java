package com.gs.fitgo.profile.application;

import com.gs.fitgo.common.api.dto.GoalBaselineDTO;
import com.gs.fitgo.common.api.dto.PlanAdviceDTO;
import com.gs.fitgo.common.api.dto.ProfileDTO;

/** M-02 对外只读接口。 */
public interface ProfileQueryService {
    ProfileDTO myProfile(Long studentId);
    GoalBaselineDTO myBaseline(Long studentId);
    ProfileDTO coachView(Long studentId);
    /** 计划参数建议：按画像给出块长与减载参数，教练自行决定是否采用。 */
    PlanAdviceDTO planAdvice(Long studentId);
}
