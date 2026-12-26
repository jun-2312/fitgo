package com.gs.fitgo.common.api;

import com.gs.fitgo.common.exception.ErrorCode;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** 统一响应 {code, message, data, traceId}，前后端解包口径一致。 */
class ApiResponseTest {

    @Test
    void 成功响应携带data与traceId() {
        ApiResponse<String> r = ApiResponse.ok("payload");
        assertEquals(ErrorCode.OK.getCode(), r.getCode());
        assertEquals("payload", r.getData());
        assertEquals("成功", r.getMessage());
        assertNotNull(r.getTraceId());
    }

    @Test
    void 失败响应data为空且码与枚举一致() {
        ApiResponse<Object> r = ApiResponse.fail(ErrorCode.GRANT_REQUIRED);
        assertEquals(40901, r.getCode());
        assertNull(r.getData());
        assertEquals(ErrorCode.GRANT_REQUIRED.getMessage(), r.getMessage());
        ApiResponse<Object> custom = ApiResponse.fail(ErrorCode.STATE_CONFLICT, "已提交，教练端稍后可见");
        assertEquals("已提交，教练端稍后可见", custom.getMessage());
    }
}
