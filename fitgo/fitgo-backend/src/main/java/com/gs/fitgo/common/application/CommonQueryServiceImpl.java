package com.gs.fitgo.common.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.gs.fitgo.common.api.PageResult;
import com.gs.fitgo.common.api.dto.AuditLogDTO;
import com.gs.fitgo.common.domain.AuditLog;
import com.gs.fitgo.common.repository.CommonMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.ArrayList;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class CommonQueryServiceImpl implements CommonQueryService {
    private final CommonMapper mapper;

    public CommonQueryServiceImpl(CommonMapper mapper) { this.mapper = mapper; }

    @Override
    public PageResult<AuditLogDTO> auditLogs(String actionType, Long operatorId, int page, int size) {
        int p = Math.max(page, 1);
        int s = Math.min(Math.max(size, 1), 100);
        LambdaQueryWrapper<AuditLog> where = Wrappers.<AuditLog>lambdaQuery()
                .eq(actionType != null && !actionType.isBlank(), AuditLog::getActionType, actionType)
                .eq(operatorId != null, AuditLog::getOperatorId, operatorId);
        Long total = mapper.selectCount(where);
        long count = total == null ? 0 : total;
        List<AuditLog> rows = count == 0 ? List.of() : mapper.selectList(Wrappers.<AuditLog>lambdaQuery()
                .eq(actionType != null && !actionType.isBlank(), AuditLog::getActionType, actionType)
                .eq(operatorId != null, AuditLog::getOperatorId, operatorId)
                .orderByDesc(AuditLog::getCreatedAt)
                .orderByDesc(AuditLog::getLogId)
                .last("LIMIT " + s + " OFFSET " + (long) (p - 1) * s));
        List<AuditLogDTO> out = new ArrayList<>();
        for (AuditLog r : rows) {
            AuditLogDTO d = new AuditLogDTO();
            d.setLogId(r.getLogId());
            d.setActionType(r.getActionType());
            d.setOperatorRole(r.getOperatorRole());
            d.setTraceId(r.getTraceId());
            d.setCreatedAt(r.getCreatedAt() == null ? "" : r.getCreatedAt().toString());
            out.add(d);
        }
        return PageResult.of(out, count, p, s);
    }
}
