package com.gs.fitgo.common.port;

import com.gs.fitgo.common.api.dto.CoachView;
import java.util.List;

/** 教练公开目录与容量端口：接口在 M-09，实现在 M-08（t_coach 唯一写入模块）。 */
public interface CoachDirectory {
    List<CoachView> list(String specialty, boolean availableOnly);
    CoachView find(Long coachId);

    /** C3：名额占用，返回 false 表示已达 20 人上限（40902）。 */
    boolean reserveCapacity(Long coachId, int capacity);

    void releaseCapacity(Long coachId);
}
