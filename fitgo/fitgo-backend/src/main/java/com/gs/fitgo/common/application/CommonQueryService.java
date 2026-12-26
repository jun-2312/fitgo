package com.gs.fitgo.common.application;

import com.gs.fitgo.common.api.PageResult;
import com.gs.fitgo.common.api.dto.AuditLogDTO;

/** M-09 对外只读接口：后台审计日志检索（仅元数据，IDX-07 脱敏），按页返回避免全量截断。 */
public interface CommonQueryService {
    /**
     * 分页检索审计日志：actionType / operatorId 可选过滤；page 从 1 开始，size 1~100。
     * 返回 { list, total, page, size, pages }，按创建时间倒序。
     */
    PageResult<AuditLogDTO> auditLogs(String actionType, Long operatorId, int page, int size);
}
