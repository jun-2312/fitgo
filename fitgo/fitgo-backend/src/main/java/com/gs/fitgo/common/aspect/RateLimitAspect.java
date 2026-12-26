package com.gs.fitgo.common.aspect;

import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.common.security.CurrentUserHolder;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import java.time.Duration;

/** NFR 限流：fitgo:limit:{uri}:{uid} 每分钟计数，超限返回 42901；短信验证码另有独立频次控制。 */
@Aspect
@Component
@Order(5)
public class RateLimitAspect {
    private final StringRedisTemplate redis;
    private final String prefix;
    private final int perMinute;

    public RateLimitAspect(StringRedisTemplate redis,
                           @Value("${fitgo.redis.limit-prefix}") String prefix,
                           @Value("${fitgo.limit.requests-per-minute}") int perMinute) {
        this.redis = redis;
        this.prefix = prefix;
        this.perMinute = perMinute;
    }

    @Before("within(com.gs.fitgo..controller..*)")
    public void limit() {
        ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attrs == null) return;
        String uri = attrs.getRequest().getRequestURI();
        CurrentUserHolder.CurrentUser u = CurrentUserHolder.get();
        String uid = u == null ? attrs.getRequest().getRemoteAddr() : String.valueOf(u.getUserId());
        String key = prefix + uri + ":" + uid;
        Long n = redis.opsForValue().increment(key);
        if (n != null && n == 1L) redis.expire(key, Duration.ofMinutes(1));
        if (n != null && n > perMinute) throw new BizException(ErrorCode.RATE_LIMITED);
    }
}
