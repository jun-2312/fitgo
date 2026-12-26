package com.gs.fitgo.auth.application;

import com.gs.fitgo.common.api.dto.BasicInfoDTO;

/** M-01 对外只读接口：下游/common 只允许注入本接口，禁止注入 auth.repository。 */
public interface AuthQueryService {
    boolean existsStudent(Long studentId);
    String maskedPhone(Long studentId);

    /** 姓名 / 性别 / 出生日期 / 年龄；学员不存在返回 null。 */
    BasicInfoDTO basicInfo(Long studentId);
}
