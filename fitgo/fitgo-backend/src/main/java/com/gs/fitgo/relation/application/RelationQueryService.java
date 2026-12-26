package com.gs.fitgo.relation.application;

import com.gs.fitgo.common.annotation.GrantType;
import com.gs.fitgo.common.api.dto.GrantItemDTO;
import com.gs.fitgo.common.api.dto.PauseIntervalView;
import com.gs.fitgo.common.api.dto.RelationView;
import java.util.List;

/** M-03 对外只读接口：下游模块与 common 端口实现只允许注入本接口。 */
public interface RelationQueryService {
    RelationView findServing(Long coachId, Long studentId);
    RelationView findById(Long relationId);
    List<RelationView> listByStudent(Long studentId);
    List<RelationView> listByCoach(Long coachId);
    /** 按关系状态批量查询（定时任务用：如 RS_04/RS_05/RS_06 的教练跟进提醒）。 */
    List<RelationView> listByStatus(List<String> statuses);
    List<GrantItemDTO> listGrants(Long relationId);
    boolean isGranted(Long relationId, GrantType type);
    /** 该关系全部暂停区间（pauseEnd 为空 = 仍在暂停）；用于复盘把暂停期日课从分母中剔除。 */
    List<PauseIntervalView> pauseIntervals(Long relationId);
    /** 该学员历史上所有关系（含已解绑）的暂停区间；用于连续打卡跳过暂停期。 */
    List<PauseIntervalView> pauseIntervalsOfStudent(Long studentId);
}
