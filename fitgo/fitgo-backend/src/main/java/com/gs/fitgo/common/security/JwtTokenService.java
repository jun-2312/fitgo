package com.gs.fitgo.common.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import javax.crypto.SecretKey;
import java.util.Base64;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.time.Duration;

/**
 * CMP-01 JWT 双令牌：访问令牌仅含 userId / role / tokenId / 过期时间（1800 s）；
 * 刷新令牌 7 天、单次使用轮换，白名单 fitgo:refresh:{jti}，吊销 fitgo:revoke:{jti}。
 * 访问令牌存前端 Pinia 内存，刷新令牌写 HttpOnly + Secure + SameSite=Strict Cookie。
 */
@Service
public class JwtTokenService {
    private final SecretKey key;
    private final long accessTtl;
    private final long refreshTtl;
    private final StringRedisTemplate redis;
    private final String revokePrefix;
    private final String refreshPrefix;

    public JwtTokenService(@Value("${fitgo.jwt.secret}") String secret,
                           @Value("${fitgo.jwt.access-ttl}") long accessTtl,
                           @Value("${fitgo.jwt.refresh-ttl}") long refreshTtl,
                           @Value("${fitgo.jwt.revoke-prefix}") String revokePrefix,
                           @Value("${fitgo.redis.key-prefix}") String keyPrefix,
                           StringRedisTemplate redis) {
        this.key = Keys.hmacShaKeyFor(Base64.getDecoder().decode(secret));
        this.accessTtl = accessTtl;
        this.refreshTtl = refreshTtl;
        this.redis = redis;
        this.revokePrefix = revokePrefix;
        this.refreshPrefix = keyPrefix + "refresh:";
    }

    public String issueAccessToken(Long userId, String role, String tokenId) {
        long now = System.currentTimeMillis();
        Map<String, Object> claims = new HashMap<>();
        claims.put("userId", userId);
        claims.put("role", role);
        claims.put("tokenId", tokenId);
        claims.put("typ", "access");
        return Jwts.builder().claims(claims)
                .issuedAt(new Date(now))
                .expiration(new Date(now + accessTtl * 1000))
                .signWith(key).compact();
    }

    /** 签发刷新令牌并登记 Redis 白名单（单次使用）。 */
    public String issueRefreshToken(Long userId, String role, String tokenId) {
        return issueRefreshToken(userId, role, tokenId, null);
    }

    /**
     * 签发刷新令牌并绑定同一令牌家族的访问令牌 jti（accessId）。
     * access 与 refresh 使用独立 jti，避免"刷新即误吊销尚未过期的其他访问令牌"；
     * refresh 时按 accessId 精确吊销本家族旧访问令牌，实现 CMP-01 单次使用轮换。
     */
    public String issueRefreshToken(Long userId, String role, String tokenId, String accessId) {
        long now = System.currentTimeMillis();
        Map<String, Object> claims = new HashMap<>();
        claims.put("userId", userId);
        claims.put("role", role);
        claims.put("tokenId", tokenId);
        claims.put("typ", "refresh");
        if (accessId != null) claims.put("accessId", accessId);
        redis.opsForValue().set(refreshPrefix + tokenId, role + ":" + userId,
                Duration.ofSeconds(refreshTtl));
        return Jwts.builder().claims(claims)
                .issuedAt(new Date(now))
                .expiration(new Date(now + refreshTtl * 1000))
                .signWith(key).compact();
    }

    public Claims parse(String token) {
        return Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
    }

    public boolean isRevoked(String jti) {
        return jti == null || Boolean.TRUE.equals(redis.hasKey(revokePrefix + jti));
    }

    public void revoke(String jti) {
        revoke(jti, accessTtl);
    }

    /** 按指定 TTL 吊销 jti。吊销 refresh 时必须覆盖其整个 refreshTtl，避免吊销窗口短于令牌寿命。 */
    public void revoke(String jti, long ttlSeconds) {
        if (jti != null) {
            redis.opsForValue().set(revokePrefix + jti, "1", Duration.ofSeconds(ttlSeconds));
        }
    }

    /** 刷新令牌单次使用：删除旧白名单成功才允许轮换。 */
    public boolean consumeRefresh(String jti) {
        return jti != null && Boolean.TRUE.equals(redis.delete(refreshPrefix + jti));
    }

    public long getAccessTtl() { return accessTtl; }
    public long getRefreshTtl() { return refreshTtl; }
}
