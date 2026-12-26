package com.gs.fitgo.relation.application;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.gs.fitgo.common.annotation.GrantType;
import com.gs.fitgo.common.port.GrantPolicy;
import com.gs.fitgo.relation.domain.DataGrant;
import com.gs.fitgo.relation.domain.GuidanceRelation;
import com.gs.fitgo.relation.repository.GrantMapper;
import com.gs.fitgo.relation.repository.RelationMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

/** M-03 实现 M-09 端口：C1 关系有效性 + C2 授权项开启（Redis 短缓存 + 显式 evict）。 */
@Service
public class RelationGrantPolicyImpl implements GrantPolicy {
    private final RelationMapper relations;
    private final GrantMapper grants;
    private final StringRedisTemplate redis;
    private final String cachePrefix;

    public RelationGrantPolicyImpl(RelationMapper relations, GrantMapper grants,
                                   StringRedisTemplate redis,
                                   @Value("${fitgo.redis.key-prefix}") String keyPrefix) {
        this.relations = relations;
        this.grants = grants;
        this.redis = redis;
        this.cachePrefix = keyPrefix + "grant:";
    }

    @Override
    public Long servingRelationId(Long coachId, Long studentId) {
        if (coachId == null || studentId == null) return null;
        GuidanceRelation r = relations.selectOne(Wrappers.<GuidanceRelation>lambdaQuery()
                .eq(GuidanceRelation::getCoachId, coachId)
                .eq(GuidanceRelation::getStudentId, studentId)
                .in(GuidanceRelation::getRelationStatus, List.of("RS_04", "RS_06")));
        return r == null ? null : r.getRelationId();
    }

    @Override
    public boolean isGranted(Long relationId, GrantType type) {
        if (relationId == null || type == null) return false;
        String key = cachePrefix + relationId + ":" + type.name();
        String cached = redis.opsForValue().get(key);
        if ("1".equals(cached)) return true;
        if ("0".equals(cached)) return false;
        DataGrant g = grants.selectOne(Wrappers.<DataGrant>lambdaQuery()
                .eq(DataGrant::getRelationId, relationId)
                .eq(DataGrant::getGrantType, type.name())
                .eq(DataGrant::getIsGranted, 1)
                .isNull(DataGrant::getRevokedAt)
                .gt(DataGrant::getValidUntil, LocalDateTime.now()));
        boolean ok = g != null;
        // 缓存 TTL 不能超过授权剩余有效期，否则授权到期后缓存仍放行，最长滞后 60 s。
        // 授权变更由 evict 立即清缓存（撤销 ≤1 s 生效）；这里只兜住「自然到期」这一路。
        long ttlSeconds = 60;
        if (ok && g.getValidUntil() != null) {
            long remain = Duration.between(LocalDateTime.now(), g.getValidUntil()).getSeconds();
            if (remain < ttlSeconds) ttlSeconds = Math.max(1, remain);
        }
        redis.opsForValue().set(key, ok ? "1" : "0", Duration.ofSeconds(ttlSeconds));
        return ok;
    }

    @Override
    public void evict(Long relationId) {
        if (relationId == null) return;
        for (GrantType t : GrantType.values()) {
            redis.delete(cachePrefix + relationId + ":" + t.name());
        }
    }
}
