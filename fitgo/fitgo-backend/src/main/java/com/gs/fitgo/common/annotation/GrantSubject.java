package com.gs.fitgo.common.annotation;

import java.lang.annotation.*;

/** 标注 ★ 接口中表示「被查看学员」的方法参数，由 GrantAspect 读取作为 C1/C2 判定主体。 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface GrantSubject {}
