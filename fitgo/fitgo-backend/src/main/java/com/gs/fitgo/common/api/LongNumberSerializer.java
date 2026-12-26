package com.gs.fitgo.common.api;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.SerializerProvider;

import java.io.IOException;

/**
 * 让分页 total 以 JSON 数字输出。
 * 全局 Jackson 配置把 Long 序列化为字符串（防止雪花 ID 精度丢失），
 * 但计数类字段（total）语义上是数字，前端分页组件需要直接做算术。
 */
public class LongNumberSerializer extends JsonSerializer<Long> {
    @Override
    public void serialize(Long value, JsonGenerator gen, SerializerProvider serializers) throws IOException {
        if (value == null) {
            gen.writeNull();
        } else {
            gen.writeNumber(value.longValue());
        }
    }
}
