package com.gs.fitgo.common.config;

import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 雪花 ID 超过 JavaScript Number.MAX_SAFE_INTEGER（2^53-1），
 * 以 JSON number 返回会被前端静默截断，导致「同意绑定」时用错 ID。
 * 这里统一把 Long 序列化为字符串；请求体中的 JSON number/string 都能正常反序列化为 Long。
 */
@Configuration
public class JacksonIdConfig {
    @Bean
    public Jackson2ObjectMapperBuilderCustomizer longIdAsString() {
        return builder -> builder
                .serializerByType(Long.class, ToStringSerializer.instance)
                .serializerByType(Long.TYPE, ToStringSerializer.instance);
    }
}
