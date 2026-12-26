package com.gs.fitgo.admin.application;

/** M-08 写操作唯一入口：教练资质与服务状态轻量审核（t_coach 唯一写入模块）。 */
public interface AdminCommandService {
    void updateServiceStatus(Long coachId, String status);

    /** 教练资质审核：PASSED 通过 / REJECTED 驳回 / EXPIRED 失效 / PENDING 重置待审。 */
    void review(Long coachId, String certStatus, Long operatorId);

    /** 学员账号状态管理：NORMAL 恢复 / FROZEN 冻结（冻结后无法登录）。 */
    void updateStudentStatus(Long studentId, String accountStatus, Long operatorId);

    /** 向全体正常学员 + 已通过教练推送系统公告。返回推送人数。 */
    int announce(String content, Long operatorId);
}
