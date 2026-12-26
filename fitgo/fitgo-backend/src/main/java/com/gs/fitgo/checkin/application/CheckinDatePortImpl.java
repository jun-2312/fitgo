package com.gs.fitgo.checkin.application;

import com.gs.fitgo.common.port.CheckinDatePort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** M-05 实现 M-09 打卡日期端口：向关系列表等上游只读暴露低敏的最近打卡日期。 */
@Service
@Transactional(readOnly = true)
public class CheckinDatePortImpl implements CheckinDatePort {
    private final CheckinQueryService query;

    public CheckinDatePortImpl(CheckinQueryService query) {
        this.query = query;
    }

    @Override
    public String lastCheckinDate(Long studentId) {
        return query.lastCheckinDate(studentId);
    }
}
