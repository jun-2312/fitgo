package com.gs.fitgo.common.port;

/** 跨模块只读/写入端口：t_student 归 M-01 所有，管理员停用/恢复学员账号经此调用。 */
public interface AccountStatusPort {
    /** 更新学员账号状态（NORMAL / FROZEN / CANCELLED）；学员不存在返回 false。 */
    boolean updateStudentStatus(Long studentId, String status);
}
