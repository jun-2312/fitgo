package com.gs.fitgo.common.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** 契约先行：API-01～30 的 DTO／错误码／路径在此统一暴露，三人据此并行。 */
@Configuration
public class OpenApiConfig {
    @Bean
    public OpenAPI fitgoOpenAPI() {
        return new OpenAPI().info(new Info()
                .title("健行 FitGo 接口契约")
                .version("0.1.0 (批次 0)")
                .description("统一前缀 /api/v1；统一响应 {code,message,data,traceId}；"
                        + "★ 接口经 @RequireGrant 切面校验 C1～C4。"));
    }
}
