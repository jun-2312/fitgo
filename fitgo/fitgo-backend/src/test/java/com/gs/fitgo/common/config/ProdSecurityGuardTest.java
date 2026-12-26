package com.gs.fitgo.common.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.junit.jupiter.api.Assertions.*;

/** P0-2 / P1-1 回归：生产环境弱配置必须 fail-fast，dev 环境放行。 */
class ProdSecurityGuardTest {

    private static final String DEFAULT_JWT = "AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8=";
    private static final String DEFAULT_AES = "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";
    private static final String STRONG = "A1b2C3d4E5f6G7h8I9j0K1l2M3n4O5p6Q7r8S9t0U1v2W3x4Y5z6";

    private ProdSecurityGuard guard(String profile, String channel, boolean devCode, String jwt, String aes) {
        MockEnvironment env = new MockEnvironment();
        if (profile != null) env.setActiveProfiles(profile);
        return new ProdSecurityGuard(env, channel, devCode, jwt, aes);
    }

    @Test
    void prod下stub通道被拒绝() {
        ProdSecurityGuard g = guard("prod", "stub", false, STRONG, STRONG);
        assertThrows(IllegalStateException.class, g::verify);
    }

    @Test
    void prod下devCode明文开关被拒绝() {
        ProdSecurityGuard g = guard("prod", "aliyun", true, STRONG, STRONG);
        assertThrows(IllegalStateException.class, g::verify);
    }

    @Test
    void prod下默认JWT密钥被拒绝() {
        ProdSecurityGuard g = guard("prod", "aliyun", false, DEFAULT_JWT, STRONG);
        assertThrows(IllegalStateException.class, g::verify);
    }

    @Test
    void prod下默认AES密钥被拒绝() {
        ProdSecurityGuard g = guard("prod", "aliyun", false, STRONG, DEFAULT_AES);
        assertThrows(IllegalStateException.class, g::verify);
    }

    @Test
    void prod下缺密钥被拒绝() {
        ProdSecurityGuard g = guard("prod", "aliyun", false, "", "");
        assertThrows(IllegalStateException.class, g::verify);
    }

    @Test
    void prod下全部合规配置放行() {
        assertDoesNotThrow(() -> guard("prod", "aliyun", false, STRONG, STRONG).verify());
    }

    @Test
    void dev环境完全放行即便stub加明文验证码() {
        assertDoesNotThrow(() -> guard("dev", "stub", true, DEFAULT_JWT, DEFAULT_AES).verify());
    }

    @Test
    void 未指定profile的测试环境放行() {
        assertDoesNotThrow(() -> guard(null, "stub", true, DEFAULT_JWT, DEFAULT_AES).verify());
    }
}
