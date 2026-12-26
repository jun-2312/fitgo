package com.gs.fitgo.common.port;

import com.gs.fitgo.common.annotation.GrantType;

/**
 * 授权判定端口（依赖倒置）：接口定义在 M-09，实现在 M-03。
 * 这样 common 不依赖 relation 模块，满足 ArchUnit「common 只依赖 M-01」与单向依赖约束。
 */
public interface GrantPolicy {
    /** C1：返回服务中/复盘关系 ID；null 表示关系无效（40303）。 */
    Long servingRelationId(Long coachId, Long studentId);

    /** C2：四类授权项是否开启且未过期（40901）。 */
    boolean isGranted(Long relationId, GrantType type);

    /** 授权变更后清除缓存，保证撤销 ≤1 s 生效。 */
    void evict(Long relationId);
}
