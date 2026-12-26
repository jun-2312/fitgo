package com.gs.fitgo.common.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/** P0-1 回归：refresh 令牌不得作为 Bearer 访问令牌使用。 */
class JwtAuthenticationFilterTest {

    private JwtTokenService tokens;
    private JwtAuthenticationFilter filter;
    private Claims claims;

    @BeforeEach
    void setUp() {
        tokens = mock(JwtTokenService.class);
        claims = mock(Claims.class);
        filter = new JwtAuthenticationFilter(tokens, new ObjectMapper());
        CurrentUserHolder.clear();
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        CurrentUserHolder.clear();
        SecurityContextHolder.clearContext();
    }

    private MockHttpServletRequest bearer(String token) {
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/v1/coaches");
        req.addHeader("Authorization", "Bearer " + token);
        return req;
    }

    @Test
    void refresh令牌当Bearer访问必须被401拒绝且不进入过滤器链() throws Exception {
        when(tokens.parse("rt")).thenReturn(claims);
        when(claims.get("typ", String.class)).thenReturn("refresh");

        MockHttpServletResponse resp = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();
        filter.doFilter(bearer("rt"), resp, chain);

        assertEquals(401, resp.getStatus(), "refresh 令牌必须返回 401");
        assertTrue(resp.getContentAsString().contains("40101"), "响应体应含 UNAUTHORIZED 业务码");
        assertNull(chain.getRequest(), "越权请求不得继续进入下游过滤器/控制器");
        assertNull(SecurityContextHolder.getContext().getAuthentication(), "不得建立认证上下文");
    }

    @Test
    void access令牌正常放行并建立认证上下文() throws Exception {
        when(tokens.parse("at")).thenReturn(claims);
        when(claims.get("typ", String.class)).thenReturn("access");
        when(claims.get("tokenId", String.class)).thenReturn("jti-1");
        when(claims.get("userId")).thenReturn(1001L);
        when(claims.get("role", String.class)).thenReturn("STUDENT");
        when(tokens.isRevoked("jti-1")).thenReturn(false);

        MockHttpServletResponse resp = new MockHttpServletResponse();
        // 在下游过滤器链执行时捕获上下文（filter 的 finally 会在返回前清空 ThreadLocal，这是正确行为）
        final Long[] seenUid = new Long[1];
        final String[] seenRole = new String[1];
        jakarta.servlet.FilterChain chain = (req, res) -> {
            CurrentUserHolder.CurrentUser u = CurrentUserHolder.get();
            seenUid[0] = u == null ? null : u.getUserId();
            seenRole[0] = u == null ? null : u.getRole();
        };
        filter.doFilter(bearer("at"), resp, chain);

        assertNotNull(seenUid[0], "合法 access 令牌应在下游建立用户上下文");
        assertEquals(1001L, seenUid[0]);
        assertEquals("STUDENT", seenRole[0]);
    }

    @Test
    void 已吊销的access令牌被401拒绝() throws Exception {
        when(tokens.parse("at-revoked")).thenReturn(claims);
        when(claims.get("typ", String.class)).thenReturn("access");
        when(claims.get("tokenId", String.class)).thenReturn("jti-2");
        when(tokens.isRevoked("jti-2")).thenReturn(true);

        MockHttpServletResponse resp = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();
        filter.doFilter(bearer("at-revoked"), resp, chain);

        assertEquals(401, resp.getStatus());
        assertTrue(resp.getContentAsString().contains("40103"));
        assertNull(chain.getRequest());
    }
}
