package com.gs.fitgo.common.port;

/**
 * 教练服务状态联动端口：接口在 M-09，实现在 M-03。
 * 管理员停用/恢复教练时，由本端口把影响传导到存量指导关系与数据授权，
 * 避免只改 t_coach.service_status 后出现「教练已停用但关系仍在服务」的悬空状态。
 */
public interface CoachServiceStatusPort {
    /** 停用/资质失效：暂停该教练服务中的关系并冻结授权，返回受影响关系数。 */
    int suspendService(Long coachId, String reason, Long operatorId);

    /** 恢复服务：恢复因停用/资质失效而暂停的关系与授权，返回受影响关系数。 */
    int resumeService(Long coachId, Long operatorId);
}
