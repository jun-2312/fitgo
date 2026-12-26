package com.gs.fitgo.relation.domain;

import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** M-03 枢纽：T-01~T-11 合法迁移、C1 服务中判定、T-04/06/07/10 审计要求。 */
class RelationStateMachineTest {

    /** 与 RelationStateMachine.ALLOWED 逐项对齐；契约抽取器 fitgo_contract.py 同源校验。 */
    private static final String[][] ALLOWED = {
            {"RS_01", "RS_02"}, {"RS_02", "RS_03"}, {"RS_03", "RS_04"},
            {"RS_04", "RS_05"}, {"RS_05", "RS_04"}, {"RS_04", "RS_06"},
            {"RS_06", "RS_04"}, {"RS_06", "RS_07"}, {"RS_04", "RS_07"},
            {"RS_05", "RS_07"}, {"RS_02", "RS_07"}, {"RS_03", "RS_07"},
    };
    @Test
    void 十二条合法迁移全部放行() {
        assertEquals(12, ALLOWED.length);
        for (String[] t : ALLOWED) {
            assertTrue(RelationStateMachine.canTransit(t[0], t[1]), t[0] + ">" + t[1]);
            assertDoesNotThrow(() -> RelationStateMachine.requireTransit(t[0], t[1]));
            assertTrue(RelationStateMachine.canTransit(
                    RelationStatus.valueOf(t[0]), RelationStatus.valueOf(t[1])));
        }
    }

    @Test
    void 非法迁移抛40905状态冲突() {
        BizException e = assertThrows(BizException.class,
                () -> RelationStateMachine.requireTransit("RS_01", "RS_04"));
        assertEquals(ErrorCode.STATE_CONFLICT, e.getErrorCode());
        assertFalse(RelationStateMachine.canTransit("RS_04", "RS_04"));
        assertFalse(RelationStateMachine.canTransit(null, "RS_04"));
        assertFalse(RelationStateMachine.canTransit("RS_07", "RS_04"));
        assertFalse(RelationStateMachine.canTransit(RelationStatus.RS_03, null));
    }

    @Test
    void C1仅RS04与RS06视为服务中() {
        assertTrue(RelationStateMachine.isServing("RS_04"));
        assertTrue(RelationStateMachine.isServing(RelationStatus.RS_06));
        for (RelationStatus s : RelationStatus.values()) {
            if (s != RelationStatus.RS_04 && s != RelationStatus.RS_06) {
                assertFalse(RelationStateMachine.isServing(s));
                BizException e = assertThrows(BizException.class,
                        () -> RelationStateMachine.requireServing(s));
                assertEquals(ErrorCode.RELATION_INVALID, e.getErrorCode());
            }
        }
        assertDoesNotThrow(() -> RelationStateMachine.requireServing(RelationStatus.RS_04));
    }

    @Test
    void 状态迁移审计要求与需求报告分析书一致() {
        String[][] audited = {
                {"RS_03", "RS_04"}, {"RS_05", "RS_04"}, {"RS_04", "RS_06"},
                {"RS_04", "RS_07"}, {"RS_05", "RS_07"}, {"RS_06", "RS_07"},
        };
        for (String[] t : audited) {
            assertTrue(RelationStateMachine.requiresAudit(t[0], t[1]), t[0] + ">" + t[1]);
        }
        assertFalse(RelationStateMachine.requiresAudit("RS_01", "RS_02"));
        assertFalse(RelationStateMachine.requiresAudit("RS_06", "RS_04"));
    }

    @Test
    void 七个状态标签完整() {
        assertEquals(7, RelationStatus.values().length);
        assertEquals("服务中", RelationStatus.RS_04.getLabel());
        assertEquals("已解绑", RelationStatus.RS_07.getLabel());
    }
}
