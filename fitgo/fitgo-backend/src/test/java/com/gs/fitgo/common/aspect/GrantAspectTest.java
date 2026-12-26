package com.gs.fitgo.common.aspect;

import com.gs.fitgo.common.annotation.GrantSubject;
import com.gs.fitgo.common.annotation.GrantType;
import com.gs.fitgo.common.annotation.RequireGrant;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.common.port.GrantPolicy;
import com.gs.fitgo.common.security.CurrentUserHolder;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** CMP-02 C1~C4 联合判定：前端隐藏仅作体验优化，服务端切面为唯一安全边界。 */
class GrantAspectTest {

    private static final long STUDENT = 1001L;
    private static final long COACH = 2001L;
    private static final long RELATION = 3001L;

    static class Target {
        public void guarded(@GrantSubject Long studentId) {}
    }

    @RequireGrant(GrantType.PROFILE_BODY)
    static class Guarded {}

    private final GrantPolicy policy = mock(GrantPolicy.class);
    private final GrantAspect aspect = new GrantAspect(policy);
    private final RequireGrant ann = Guarded.class.getAnnotation(RequireGrant.class);

    private JoinPoint joinPoint() throws NoSuchMethodException {
        Method m = Target.class.getMethod("guarded", Long.class);
        MethodSignature sig = mock(MethodSignature.class);
        when(sig.getMethod()).thenReturn(m);
        JoinPoint jp = mock(JoinPoint.class);
        when(jp.getSignature()).thenReturn(sig);
        when(jp.getArgs()).thenReturn(new Object[]{STUDENT});
        return jp;
    }

    @AfterEach
    void tearDown() { CurrentUserHolder.clear(); }

    @Test
    void C4学员查看本人数据天然放行且不查授权() throws Exception {
        CurrentUserHolder.set(new CurrentUserHolder.CurrentUser(STUDENT, "STUDENT", "jti"));
        assertDoesNotThrow(() -> aspect.check(joinPoint(), ann));
        verifyNoInteractions(policy);
    }

    @Test
    void C4非教练角色访问他人数据应40302() throws Exception {
        CurrentUserHolder.set(new CurrentUserHolder.CurrentUser(9999L, "ADMIN", "jti"));
        BizException e = assertThrows(BizException.class, () -> aspect.check(joinPoint(), ann));
        assertEquals(ErrorCode.FORBIDDEN_ROLE, e.getErrorCode());
        verifyNoInteractions(policy);
    }

    @Test
    void 无令牌应40101() throws Exception {
        BizException e = assertThrows(BizException.class, () -> aspect.check(joinPoint(), ann));
        assertEquals(ErrorCode.UNAUTHORIZED, e.getErrorCode());
    }

    @Test
    void C1无服务中关系应40303() throws Exception {
        CurrentUserHolder.set(new CurrentUserHolder.CurrentUser(COACH, "COACH", "jti"));
        when(policy.servingRelationId(COACH, STUDENT)).thenReturn(null);
        BizException e = assertThrows(BizException.class, () -> aspect.check(joinPoint(), ann));
        assertEquals(ErrorCode.RELATION_INVALID, e.getErrorCode());
    }

    @Test
    void C2授权项未开启应40901() throws Exception {
        CurrentUserHolder.set(new CurrentUserHolder.CurrentUser(COACH, "COACH", "jti"));
        when(policy.servingRelationId(COACH, STUDENT)).thenReturn(RELATION);
        when(policy.isGranted(RELATION, GrantType.PROFILE_BODY)).thenReturn(false);
        BizException e = assertThrows(BizException.class, () -> aspect.check(joinPoint(), ann));
        assertEquals(ErrorCode.GRANT_REQUIRED, e.getErrorCode());
        verify(policy).isGranted(RELATION, GrantType.PROFILE_BODY);
    }

    @Test
    void C1C2C4全部满足时放行() throws Exception {
        CurrentUserHolder.set(new CurrentUserHolder.CurrentUser(COACH, "COACH", "jti"));
        when(policy.servingRelationId(COACH, STUDENT)).thenReturn(RELATION);
        when(policy.isGranted(RELATION, GrantType.PROFILE_BODY)).thenReturn(true);
        assertDoesNotThrow(() -> aspect.check(joinPoint(), ann));
    }

    @Test
    void 缺少授权主体标识应42201() throws Exception {
        CurrentUserHolder.set(new CurrentUserHolder.CurrentUser(COACH, "COACH", "jti"));
        MethodSignature sig = mock(MethodSignature.class);
        when(sig.getMethod()).thenReturn(Target.class.getMethod("guarded", Long.class));
        JoinPoint jp = mock(JoinPoint.class);
        when(jp.getSignature()).thenReturn(sig);
        when(jp.getArgs()).thenReturn(new Object[]{(Object) null});
        BizException e = assertThrows(BizException.class, () -> aspect.check(jp, ann));
        assertEquals(ErrorCode.PARAM_INVALID, e.getErrorCode());
    }
}
