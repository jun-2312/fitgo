package com.gs.fitgo.common.audit;

import com.gs.fitgo.common.domain.AuditLog;
import com.gs.fitgo.common.repository.CommonMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/** 审计日志对匿名/无目标场景的参数兜底：NOT NULL 列不得落 null（否则 MyBatis-Plus 跳过字段导致插入失败）。 */
class AuditLoggerTest {

    @Test
    void nullOperatorAndTarget_should_fall_back_to_zero() {
        CommonMapper mapper = mock(CommonMapper.class);
        AuditLogger logger = new AuditLogger(mapper);

        logger.log(null, "ANONYMOUS", "ACCESS_DENIED", "AUTH", null, null, "token missing");

        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(mapper).insert(captor.capture());
        AuditLog row = captor.getValue();
        assertNotNull(row.getLogId());
        assertEquals(0L, row.getOperatorId());
        assertEquals("ANONYMOUS", row.getOperatorRole());
        assertEquals("ACCESS_DENIED", row.getActionType());
        assertEquals("AUTH", row.getTargetType());
        assertEquals(0L, row.getTargetId());
        assertNotNull(row.getTraceId());
        assertTrue(!row.getTraceId().isBlank(), "trace_id 不得为空");
        assertNull(row.getBeforeValue());
        assertEquals("token missing", row.getAfterValue());
    }
}
