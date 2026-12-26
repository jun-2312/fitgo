package com.gs.fitgo.common.aspect;

import com.gs.fitgo.common.annotation.GrantSubject;
import com.gs.fitgo.common.annotation.RequireGrant;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.common.port.GrantPolicy;
import com.gs.fitgo.common.security.CurrentUserHolder;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import java.lang.annotation.Annotation;

/**
 * CMP-02 @RequireGrant 切面：C1～C4 联合判定（概要设计 6.1.3）。
 * C4 令牌有效且角色为 COACH → 40302；C1 关系 RS_04/RS_06 → 40303；
 * C2 对应授权项开启且未过期 → 40901；C3 名额上限在确认绑定命令中判定 → 40902。
 * 前端隐藏仅作体验优化，不作为安全手段。
 */
@Aspect
@Component
@Order(10)
public class GrantAspect {
    private final GrantPolicy policy;

    public GrantAspect(GrantPolicy policy) { this.policy = policy; }

    @Before("@annotation(requireGrant)")
    public void check(JoinPoint jp, RequireGrant requireGrant) {
        CurrentUserHolder.CurrentUser user = CurrentUserHolder.get();
        if (user == null) throw new BizException(ErrorCode.UNAUTHORIZED);

        Long studentId = subject(jp);
        if (studentId == null) throw new BizException(ErrorCode.PARAM_INVALID, "缺少授权主体标识");
        // C4 复核：学员查看本人数据（P-14 阶段报告）天然放行；其余场景必须 COACH
        if ("STUDENT".equals(user.getRole()) && user.getUserId().equals(studentId)) return;
        if (!"COACH".equals(user.getRole())) throw new BizException(ErrorCode.FORBIDDEN_ROLE);

        Long relationId = policy.servingRelationId(user.getUserId(), studentId);
        if (relationId == null) {
            throw new BizException(ErrorCode.RELATION_INVALID,
                    "未找到与该学员的服务中指导关系：需教练先同意绑定、学员完成授权，才能查看数据");
        }
        if (!policy.isGranted(relationId, requireGrant.value())) {
            throw new BizException(ErrorCode.GRANT_REQUIRED,
                    "学员尚未开启「" + requireGrant.value().getLabel() + "」授权，无法查看该数据");
        }
    }

    private Long subject(JoinPoint jp) {
        MethodSignature sig = (MethodSignature) jp.getSignature();
        Annotation[][] anns = sig.getMethod().getParameterAnnotations();
        Object[] args = jp.getArgs();
        for (int i = 0; i < anns.length && i < args.length; i++) {
            for (Annotation a : anns[i]) {
                if (a instanceof GrantSubject) {
                    Object v = args[i];
                    if (v instanceof Number) return ((Number) v).longValue();
                    if (v instanceof String) return Long.valueOf((String) v);
                }
            }
        }
        // 兜底：cycleId 类接口（API-26）由请求参数 sid 携带授权主体，不新增 API 编号
        ServletRequestAttributes attrs =
                (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attrs != null) {
            String sid = attrs.getRequest().getParameter("sid");
            if (sid != null && !sid.isBlank()) {
                try {
                    return Long.valueOf(sid.trim());
                } catch (NumberFormatException bad) {
                    throw new BizException(ErrorCode.PARAM_INVALID, "授权主体标识不合法");
                }
            }
        }
        return null;
    }
}
