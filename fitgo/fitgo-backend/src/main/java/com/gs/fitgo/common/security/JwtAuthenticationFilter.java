package com.gs.fitgo.common.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gs.fitgo.common.api.ApiResponse;
import com.gs.fitgo.common.exception.ErrorCode;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
import java.util.List;

/** 无状态 JWT 过滤链：解析 Bearer → 校验吊销 → 写 CurrentUserHolder 与 SecurityContext。 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {
    private final JwtTokenService tokens;
    private final ObjectMapper mapper;

    public JwtAuthenticationFilter(JwtTokenService tokens, ObjectMapper mapper) {
        this.tokens = tokens;
        this.mapper = mapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse resp, FilterChain chain)
            throws ServletException, IOException {
        String header = req.getHeader(HttpHeaders.AUTHORIZATION);
        try {
            if (header != null && header.startsWith("Bearer ")) {
                Claims c = tokens.parse(header.substring(7));
                // 安全边界：refresh 令牌与 access 令牌同密钥签名、同带 userId/role/tokenId，
                // 若此处不校验 typ，7 天有效的 refresh 令牌可直接作为 Bearer 访问全部接口，
                // 绕过 30 分钟 access 有效期与令牌家族吊销。必须是 access 类型才放行。
                if (!"access".equals(c.get("typ", String.class))) {
                    write(resp, ErrorCode.UNAUTHORIZED);
                    return;
                }
                String jti = c.get("tokenId", String.class);
                if (tokens.isRevoked(jti)) {
                    write(resp, ErrorCode.TOKEN_REVOKED);
                    return;
                }
                Object rawUid = c.get("userId");
                Long uid = rawUid instanceof Number ? ((Number) rawUid).longValue() : null;
                String role = c.get("role", String.class);
                if (uid == null || role == null || jti == null) {
                    write(resp, ErrorCode.UNAUTHORIZED);
                    return;
                }
                CurrentUserHolder.set(new CurrentUserHolder.CurrentUser(uid, role, jti));
                SecurityContextHolder.getContext().setAuthentication(
                        new UsernamePasswordAuthenticationToken(uid, null,
                                List.of(new SimpleGrantedAuthority("ROLE_" + role))));
            }
            chain.doFilter(req, resp);
        } catch (ExpiredJwtException e) {
            write(resp, ErrorCode.TOKEN_EXPIRED);
        } catch (JwtException | IllegalArgumentException e) {
            write(resp, ErrorCode.UNAUTHORIZED);
        } finally {
            CurrentUserHolder.clear();
            SecurityContextHolder.clearContext();
        }
    }

    private void write(HttpServletResponse resp, ErrorCode ec) throws IOException {
        resp.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        resp.setContentType(MediaType.APPLICATION_JSON_VALUE);
        resp.setCharacterEncoding("UTF-8");
        mapper.writeValue(resp.getWriter(), ApiResponse.fail(ec));
    }
}
