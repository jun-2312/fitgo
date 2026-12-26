package com.gs.fitgo.admin.application;

import com.gs.fitgo.common.api.dto.CoachProfileDTO;
import com.gs.fitgo.common.api.dto.CoachProfileView;

/** M-08 教练个人中心：教练自助维护画像（教龄、擅长领域、擅长人群、简介），只读展示资质与名额。 */
public interface CoachProfileService {

    CoachProfileView get(Long coachId);

    CoachProfileView save(Long coachId, CoachProfileDTO dto);
}
