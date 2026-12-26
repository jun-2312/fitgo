package com.gs.fitgo.relation.application;

import com.gs.fitgo.common.api.dto.ConfirmDTO;
import com.gs.fitgo.common.api.dto.GrantSubmitDTO;
import com.gs.fitgo.common.api.dto.RelationApplyDTO;
import java.util.Map;

/** M-03 写操作唯一入口：IDX-06 要求 DT-05 与 DT-06 在同一事务完成，禁止中间态。 */
public interface RelationCommandService {
    Long apply(Long operatorId, String role, RelationApplyDTO dto);
    void confirm(Long relationId, Long operatorId, String role, ConfirmDTO dto);
    Map<String, Object> submitGrants(Long relationId, Long studentId, GrantSubmitDTO dto);
    void revokeGrant(Long relationId, Long studentId, String type);
    void unbind(Long relationId, Long operatorId, String role, String endReason);
    Long renew(Long relationId, Long coachId, Integer nextCycleWeeks);
    /** T-05 暂停服务（RS_04 → RS_05），关系成员本人可操作。 */
    void pause(Long relationId, Long operatorId, String role);
    /** T-06 恢复服务（RS_05 → RS_04）。 */
    void resume(Long relationId, Long operatorId, String role);
}
