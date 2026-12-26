package com.gs.fitgo.common.annotation;

import java.lang.annotation.*;

/**
 * 服务端数据权限注解（CMP-02 授权校验切面落点）。
 * 标注在 ★ 接口上：教练数据权限 = 绑定关系有效 ∧ 对应授权项已开启 ∧ 令牌有效。
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RequireGrant {
    GrantType value();
}
