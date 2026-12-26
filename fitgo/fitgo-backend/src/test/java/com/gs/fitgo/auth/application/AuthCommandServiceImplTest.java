package com.gs.fitgo.auth.application;

import com.gs.fitgo.auth.repository.AuthMapper;
import com.gs.fitgo.common.api.dto.TokenPairDTO;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.common.outbound.HttpOutboundClient;
import com.gs.fitgo.common.port.AccountDirectory;
import com.gs.fitgo.common.security.JwtTokenService;
import com.gs.fitgo.common.util.AesEncryptor;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** M-01：刷新令牌单次轮换 + 令牌家族精确吊销，对应批次 6 会话治理回归。 */
class AuthCommandServiceImplTest {

    private final AuthMapper mapper = mock(AuthMapper.class);
    private final AesEncryptor aes = mock(AesEncryptor.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
    private final JwtTokenService tokens = mock(JwtTokenService.class);
    private final AccountDirectory accounts = mock(AccountDirectory.class);
    private final HttpOutboundClient outbound = mock(HttpOutboundClient.class);
    private final Claims claims = mock(Claims.class);
    private AuthCommandServiceImpl service;

    @SuppressWarnings("unchecked")
    @BeforeEach
    void setUp() {
        ValueOperations<String, String> vo = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(vo);
        when(vo.increment(anyString())).thenReturn(1L);
        service = new AuthCommandServiceImpl(mapper, aes, encoder, redis, tokens,
                accounts, outbound, mock(com.gs.fitgo.common.photo.PhotoService.class), "fitgo:");
    }

    private void validRefreshClaims() {
        when(claims.get("typ", String.class)).thenReturn("refresh");
        when(claims.get("tokenId", String.class)).thenReturn("old-refresh");
        when(claims.get("accessId", String.class)).thenReturn("old-access");
        when(claims.get("userId")).thenReturn(1001L);
        when(claims.get("role", String.class)).thenReturn("STUDENT");
        when(tokens.parse("rt-token")).thenReturn(claims);
        when(tokens.consumeRefresh("old-refresh")).thenReturn(true);
        when(tokens.getAccessTtl()).thenReturn(1800L);
        when(tokens.getRefreshTtl()).thenReturn(604800L);
        when(tokens.issueAccessToken(eq(1001L), eq("STUDENT"), anyString())).thenReturn("new-at");
        when(tokens.issueRefreshToken(eq(1001L), eq("STUDENT"), anyString(), anyString())).thenReturn("new-rt");
    }

    @Test
    void 刷新时access与refresh使用独立jti且accessId绑定旧家族() {
        validRefreshClaims();
        TokenPairDTO dto = service.refresh("rt-token");
        assertEquals("new-at", dto.getAccessToken());
        assertEquals("new-rt", dto.getRefreshToken());
        assertEquals("STUDENT", dto.getRole());
        assertEquals(1001L, dto.getUserId());
        assertEquals(1800L, dto.getExpiresIn());

        ArgumentCaptor<String> aj = ArgumentCaptor.forClass(String.class);
        verify(tokens).issueAccessToken(eq(1001L), eq("STUDENT"), aj.capture());
        ArgumentCaptor<String> rj = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> aid = ArgumentCaptor.forClass(String.class);
        verify(tokens).issueRefreshToken(eq(1001L), eq("STUDENT"), rj.capture(), aid.capture());
        assertNotEquals(aj.getValue(), rj.getValue(), "access 与 refresh 必须独立 jti");
        assertEquals(aj.getValue(), aid.getValue(), "refresh 必须绑定本家族 access jti");
    }

    @Test
    void 刷新精确吊销旧refresh与旧access() {
        validRefreshClaims();
        service.refresh("rt-token");
        verify(tokens).consumeRefresh("old-refresh");
        // 旧 refresh 按 refreshTtl(7 天) 吊销，杜绝吊销窗口短于令牌寿命
        verify(tokens).revoke("old-refresh", 604800L);
        verify(tokens).revoke("old-access");
    }

    @Test
    void 刷新令牌已使用时返回40103且不签发新令牌() {
        validRefreshClaims();
        when(tokens.consumeRefresh("old-refresh")).thenReturn(false);
        BizException e = assertThrows(BizException.class, () -> service.refresh("rt-token"));
        assertEquals(ErrorCode.TOKEN_REVOKED, e.getErrorCode());
        verify(tokens, never()).issueAccessToken(anyLong(), anyString(), anyString());
    }

    @Test
    void 非刷新类型令牌或空令牌应被拒绝() {
        when(tokens.parse("at-token")).thenReturn(claims);
        when(claims.get("typ", String.class)).thenReturn("access");
        BizException e = assertThrows(BizException.class, () -> service.refresh("at-token"));
        assertEquals(ErrorCode.UNAUTHORIZED, e.getErrorCode());
        assertEquals(ErrorCode.UNAUTHORIZED,
                assertThrows(BizException.class, () -> service.refresh("  ")).getErrorCode());
    }

    @Test
    void 验证码格式与登录参数校验() {
        assertEquals(ErrorCode.PARAM_INVALID,
                assertThrows(BizException.class, () -> service.sendSmsCode("123")).getErrorCode());
        assertEquals(ErrorCode.PARAM_INVALID,
                assertThrows(BizException.class, () -> service.login("13800138000", " ")).getErrorCode());
    }

    @Test
    void 密码错误或验证码当作密码必须被拒绝() {
        // CHG-01：验证码不再是登录凭据；6 位验证码作为密码也要走 BCrypt 校验并失败
        when(mapper.selectOne(any())).thenReturn(null);
        when(accounts.findByDigest(anyString())).thenReturn(null);
        BizException e = assertThrows(BizException.class, () -> service.login("13800138000", "123456"));
        assertEquals(ErrorCode.UNAUTHORIZED, e.getErrorCode());
    }

    @Test
    void 注册密码强度不足被拒绝() {
        assertEquals(ErrorCode.PARAM_INVALID,
                assertThrows(BizException.class, () -> service.register("13800138000", "123456", "weak"))
                        .getErrorCode());
    }

    @Test
    void 找回密码格式错误被拒绝() {
        assertEquals(ErrorCode.PARAM_INVALID,
                assertThrows(BizException.class, () -> service.resetPassword("13800138000", "123456", "short"))
                        .getErrorCode());
    }

    @SuppressWarnings("unchecked")
    private void stubSmsRedis() {
        ValueOperations<String, String> vo = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(vo);
        when(redis.hasKey(anyString())).thenReturn(false);
        when(vo.increment(anyString())).thenReturn(1L);
        when(tokens.getAccessTtl()).thenReturn(1800L);
        when(tokens.issueAccessToken(anyLong(), anyString(), anyString())).thenReturn("at");
        when(tokens.issueRefreshToken(anyLong(), anyString(), anyString(), anyString())).thenReturn("rt");
    }

    @Test
    void 明文验证码开关关闭时即使stub也不回显devCode() {
        stubSmsRedis();
        when(outbound.isStub("E-03")).thenReturn(true);
        ReflectionTestUtils.setField(service, "devCodeEnabled", false);
        Map<String, Object> out = service.sendSmsCode("13800003333");
        assertFalse(out.containsKey("devCode"), "开关关闭时绝不返回 devCode");
    }

    @Test
    void 明文验证码仅在开关开启且stub时回显() {
        stubSmsRedis();
        when(outbound.isStub("E-03")).thenReturn(true);
        ReflectionTestUtils.setField(service, "devCodeEnabled", true);
        Map<String, Object> out = service.sendSmsCode("13800004444");
        assertTrue(out.containsKey("devCode"), "dev 联调开关开启时应返回 devCode");
    }

    @Test
    void 真实通道发送失败时抛出内部错误且不回显验证码() {
        stubSmsRedis();
        when(outbound.isStub("E-03")).thenReturn(false);
        when(outbound.sendSms(anyString(), anyString())).thenReturn(false);
        ReflectionTestUtils.setField(service, "devCodeEnabled", true);
        BizException e = assertThrows(BizException.class, () -> service.sendSmsCode("13800005555"));
        assertEquals(ErrorCode.INTERNAL_ERROR, e.getErrorCode());
    }
}
