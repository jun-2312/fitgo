package com.gs.fitgo.common.security;

import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** CMP-01：访问/刷新令牌载荷、Redis 白名单单次消费、吊销前缀。 */
class JwtTokenServiceTest {

    /** 32 字节 Base64 测试密钥，与 application.yml 默认值同规格（禁止用于生产）。 */
    private static final String SECRET = "AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8=";

    @SuppressWarnings("unchecked")
    private static JwtTokenService service(StringRedisTemplate redis) {
        ValueOperations<String, String> v = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(v);
        return new JwtTokenService(SECRET, 1800L, 604800L, "fitgo:revoke:", "fitgo:", redis);
    }

    @Test
    void 访问令牌载荷只含必要声明() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        JwtTokenService s = service(redis);
        String at = s.issueAccessToken(1001L, "STUDENT", "access-jti");
        Claims c = s.parse(at);
        assertEquals("access", c.get("typ", String.class));
        assertEquals("access-jti", c.get("tokenId", String.class));
        assertEquals("STUDENT", c.get("role", String.class));
        assertEquals(1001L, ((Number) c.get("userId")).longValue());
        assertNotNull(c.getIssuedAt());
        assertNotNull(c.getExpiration());
        assertEquals(1800L, s.getAccessTtl());
        assertEquals(604800L, s.getRefreshTtl());
    }

    @Test
    void 刷新令牌绑定accessId组成令牌家族并登记白名单() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        JwtTokenService s = service(redis);
        String rt = s.issueRefreshToken(1001L, "STUDENT", "refresh-jti", "access-jti");
        Claims c = s.parse(rt);
        assertEquals("refresh", c.get("typ", String.class));
        assertEquals("refresh-jti", c.get("tokenId", String.class));
        assertEquals("access-jti", c.get("accessId", String.class));
        verify(redis.opsForValue()).set(eq("fitgo:refresh:refresh-jti"), eq("STUDENT:1001"),
                any(Duration.class));
    }

    @Test
    void 刷新令牌单次消费成功后旧白名单删除() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        JwtTokenService s = service(redis);
        when(redis.delete("fitgo:refresh:r1")).thenReturn(true);
        assertTrue(s.consumeRefresh("r1"));
        when(redis.delete("fitgo:refresh:r1")).thenReturn(false);
        assertFalse(s.consumeRefresh("r1"));
        assertFalse(s.consumeRefresh(null));
    }

    @Test
    void 吊销集合按访问令牌有效期存留() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        JwtTokenService s = service(redis);
        when(redis.hasKey("fitgo:revoke:a1")).thenReturn(true);
        assertTrue(s.isRevoked("a1"));
        assertTrue(s.isRevoked(null));
        assertFalse(s.isRevoked("a2"));
        s.revoke("a2");
        verify(redis.opsForValue()).set(eq("fitgo:revoke:a2"), eq("1"), any(Duration.class));
        s.revoke(null);          // 空 jti 不得写 Redis
        verify(redis.opsForValue(), times(1)).set(anyString(), eq("1"), any(Duration.class));
    }
}
