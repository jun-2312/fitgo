package com.gs.fitgo.checkin.application;

import com.gs.fitgo.common.api.dto.CheckinBackfillDTO;
import com.gs.fitgo.common.api.dto.CheckinSubmitDTO;
import com.gs.fitgo.common.api.dto.PhotoCredentialDTO;
import java.util.Map;

/** M-05 写操作唯一入口：逐组打卡（幂等）、照片凭证、汇总快照同步。 */
public interface CheckinCommandService {
    Map<String, Object> submit(Long studentId, CheckinSubmitDTO dto);
    /**
     * 教练／管理员代学员补交近 14 天（含今天）内任意一天的训练打卡：按所选日期写入 occurred_at 与汇总，
     * 绕过「确认接收」门禁；该日期还没有日课时按模板克隆一节补录日课（weekNo=0）。全程记录审计。
     */
    Map<String, Object> backfill(Long operatorId, String operatorRole, Long studentId, CheckinBackfillDTO dto);
    PhotoCredentialDTO photoCredential(Long studentId, String photoKey);
    /** 学员撤回自己误录的一组：重算会话容量与当日汇总；当天最后一组删完则该会话一并移除。 */
    Map<String, Object> removeSet(Long studentId, Long recordId);
}
