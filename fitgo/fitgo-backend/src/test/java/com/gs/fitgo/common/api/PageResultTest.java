package com.gs.fitgo.common.api;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** PageResult 的 JSON 契约：total 必须是数字（不受全局 Long→String 影响），pages 派生正确。 */
class PageResultTest {

    private final ObjectMapper mapper = new ObjectMapper()
            .registerModule(new SimpleModule()
                    .addSerializer(Long.class, ToStringSerializer.instance)
                    .addSerializer(Long.TYPE, ToStringSerializer.instance));

    @Test
    void total_should_be_json_number_even_when_long_is_serialized_as_string() throws Exception {
        PageResult<String> page = PageResult.of(List.of("a", "b"), 42L, 2, 10);
        String json = mapper.writeValueAsString(page);

        Map<String, Object> body = mapper.readValue(json, new TypeReference<>() { });
        // 42 < 2^53，若被写成字符串则会读到 String 类型
        assertTrue(body.get("total") instanceof Number, "total 应为 JSON number，实际: " + json);
        assertEquals(42, ((Number) body.get("total")).intValue());
        assertEquals(5, ((Number) body.get("pages")).intValue());
        assertEquals(2, ((Number) body.get("page")).intValue());
        assertEquals(10, ((Number) body.get("size")).intValue());
    }

    @Test
    void pages_should_be_at_least_one() {
        assertEquals(1, PageResult.of(List.of(), 0L, 1, 10).getPages());
        assertEquals(1, PageResult.of(List.of(), 10L, 1, 10).getPages());
        assertEquals(2, PageResult.of(List.of(), 11L, 1, 10).getPages());
    }
}
