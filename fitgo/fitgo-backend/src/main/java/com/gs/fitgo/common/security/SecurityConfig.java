package com.gs.fitgo.common.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gs.fitgo.common.api.ApiResponse;
import com.gs.fitgo.common.exception.ErrorCode;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/** C4 服务端角色鉴权：无状态 JWT 过滤链，角色决定功能入口，切面决定数据可见性。 */
@Configuration
public class SecurityConfig {

    /** BCrypt cost=10，口令禁止明文（NFR-S）。 */
    @Bean
    public PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(10); }

    /** 过滤链只由 Spring Security 注册一次，避免 Filter bean 被 Servlet 容器重复挂载。 */
    @Bean
    public FilterRegistrationBean<JwtAuthenticationFilter> disableJwtAutoRegistration(JwtAuthenticationFilter f) {
        FilterRegistrationBean<JwtAuthenticationFilter> bean = new FilterRegistrationBean<>(f);
        bean.setEnabled(false);
        return bean;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, JwtAuthenticationFilter jwt,
                                           ObjectMapper mapper) throws Exception {
        http.csrf(csrf -> csrf.disable())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .exceptionHandling(e -> e
                .authenticationEntryPoint((req, resp, ex) -> json(resp, HttpServletResponse.SC_UNAUTHORIZED,
                        ErrorCode.UNAUTHORIZED, mapper))
                .accessDeniedHandler((req, resp, ex) -> json(resp, HttpServletResponse.SC_FORBIDDEN,
                        ErrorCode.FORBIDDEN_ROLE, mapper)))
            .authorizeHttpRequests(auth -> auth
                // 改密码需登录态（当前用户令牌），不能走 /auth/** 的公示白名单
                .requestMatchers("/api/v1/auth/change-password").authenticated()
                .requestMatchers("/api/v1/health", "/api/v1/auth/**", "/api/v1/dict/**",
                                 // 签名 URL 自带时效与 HMAC 校验，供 <img>/<video> 直接加载；未签名访问一律 403
                                 "/api/v1/photos/stub/**",
                                 "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                .requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
                .anyRequest().authenticated())
            .addFilterBefore(jwt, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    private static void json(HttpServletResponse resp, int status, ErrorCode ec,
                             ObjectMapper mapper) throws java.io.IOException {
        resp.setStatus(status);
        resp.setContentType(MediaType.APPLICATION_JSON_VALUE);
        resp.setCharacterEncoding("UTF-8");
        mapper.writeValue(resp.getWriter(), ApiResponse.fail(ec));
    }
}
