package com.gs.fitgo.common.audit;

import com.gs.fitgo.common.domain.AuditLog;
import com.gs.fitgo.common.repository.CommonMapper;
import com.gs.fitgo.common.util.DesensitizeUtil;
import com.gs.fitgo.common.util.SnowflakeId;
import com.gs.fitgo.common.util.TraceIdUtil;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;

/** CMP-06 审计日志：独立事务写入，业务回滚不撤销留痕；仅元数据，前后值脱敏（IDX-07）。 */
@Component
public class AuditLogger {
    private final CommonMapper mapper;

    public AuditLogger(CommonMapper mapper) { this.mapper = mapper; }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void log(Long operatorId, String operatorRole, String actionType,
                    String targetType, Long targetId, String beforeValue, String afterValue) {
        LocalDateTime now = LocalDateTime.now();
        AuditLog row = new AuditLog();
        row.setLogId(SnowflakeId.next());
        // operator_id 非空：匿名/系统操作统一记 0，避免调用方传 null 触发数据库约束异常
        row.setOperatorId(operatorId == null ? 0L : operatorId);
        row.setOperatorRole(operatorRole);
        row.setActionType(actionType);
        row.setTargetType(targetType);
        // target_id 同样非空：无具体目标（如登录锁定）记 0，避免 MyBatis-Plus 跳过 null 字段导致插入失败
        row.setTargetId(targetId == null ? 0L : targetId);
        row.setBeforeValue(DesensitizeUtil.brief(beforeValue));
        row.setAfterValue(DesensitizeUtil.brief(afterValue));
        String traceId = TraceIdUtil.current();
        row.setTraceId(traceId == null || traceId.isBlank() ? "-" : traceId);
        row.setCreatedAt(now);
        row.setUpdatedAt(now);
        mapper.insert(row);
    }
}
