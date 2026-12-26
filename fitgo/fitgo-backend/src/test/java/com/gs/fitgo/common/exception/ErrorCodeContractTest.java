package com.gs.fitgo.common.exception;

import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Assumptions;

import static org.junit.jupiter.api.Assertions.*;

/** 前后端共用一份错误码：直接读取 frontend/src/types/errorCode.ts 逐项比对。 */
class ErrorCodeContractTest {

    private static Path tsFile() {
        for (String p : new String[]{
                "../fitgo-frontend/src/types/errorCode.ts",
                "../../fitgo-frontend/src/types/errorCode.ts",
                "fitgo/fitgo-frontend/src/types/errorCode.ts"}) {
            Path f = Paths.get(p);
            if (Files.isRegularFile(f)) return f;
        }
        return null;
    }

    @Test
    void 枚举编码唯一且of可反查() {
        Map<Integer, String> seen = new LinkedHashMap<>();
        for (ErrorCode e : ErrorCode.values()) {
            assertFalse(seen.containsKey(e.getCode()), "错误码重复: " + e.getCode());
            seen.put(e.getCode(), e.name());
            assertSame(e, ErrorCode.of(e.getCode()));
            assertNotNull(e.getMessage());
        }
        assertEquals(12, seen.size());
        assertSame(ErrorCode.INTERNAL_ERROR, ErrorCode.of(99999));
    }

    @Test
    void 与前端TypeScript枚举逐项一致() throws Exception {
        Path f = tsFile();
        Assumptions.assumeTrue(f != null, "前端 errorCode.ts 不在测试工作目录，跳过跨语言契约校验");
        String src = Files.readString(f);
        Matcher m = Pattern.compile("^\\s*(\\w+):\\s*(\\d{5}),", Pattern.MULTILINE).matcher(src);
        Map<String, Integer> ts = new LinkedHashMap<>();
        while (m.find()) ts.put(m.group(1), Integer.parseInt(m.group(2)));
        assertEquals(ErrorCode.values().length, ts.size(), "前后端错误码数量不一致");
        for (ErrorCode e : ErrorCode.values()) {
            assertTrue(ts.containsKey(e.name()), "前端缺少 " + e.name());
            assertEquals(e.getCode(), ts.get(e.name()), e.name() + " 编码不一致");
        }
    }
}
