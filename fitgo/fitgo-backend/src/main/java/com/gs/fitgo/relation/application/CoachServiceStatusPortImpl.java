package com.gs.fitgo.relation.application;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.gs.fitgo.common.audit.AuditLogger;
import com.gs.fitgo.common.notify.NotifyService;
import com.gs.fitgo.common.port.CoachServiceStatusPort;
import com.gs.fitgo.common.port.GrantPolicy;
import com.gs.fitgo.common.util.SnowflakeId;
import com.gs.fitgo.relation.domain.DataGrant;
import com.gs.fitgo.relation.domain.GuidanceRelation;
import com.gs.fitgo.relation.domain.RelationPause;
import com.gs.fitgo.relation.repository.GrantMapper;
import com.gs.fitgo.relation.repository.RelationMapper;
import com.gs.fitgo.relation.repository.RelationPauseMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * M-03 实现 M-09 端口：管理员停用/恢复教练时，把状态传导到存量指导关系与授权。
 *
 * <p>冻结授权采用「保留 is_granted/revoked_at，只把 valid_until 置为当前时刻」的可逆方式：
 * 学员没有撤销过的授权在教练恢复服务后顺延，不需要重新逐项同意；已撤销的项不会自动恢复。
 * 管理员强制暂停属于运营动作，不走用户侧 T-05/T-06 状态机，但必须留审计。</p>
 */
@Service
public class CoachServiceStatusPortImpl implements CoachServiceStatusPort {
    private static final List<String> ACTIVE = List.of("RS_04", "RS_05", "RS_06");

    private final RelationMapper relations;
    private final GrantMapper grants;
    private final GrantPolicy policy;
    private final AuditLogger audit;
    private final NotifyService notify;
    private final int grantValidDays;
    /** 可选注入：暂停区间表（管理员停用/恢复教练同样计入暂停期）。 */
    private RelationPauseMapper pauses;

    @Autowired(required = false)
    public void setPauseMapper(RelationPauseMapper pauses) {
        this.pauses = pauses;
    }

    public CoachServiceStatusPortImpl(RelationMapper relations, GrantMapper grants,
                                      GrantPolicy policy, AuditLogger audit, NotifyService notify,
                                      @Value("${fitgo.limit.grant-valid-days}") int grantValidDays) {
        this.relations = relations;
        this.grants = grants;
        this.policy = policy;
        this.audit = audit;
        this.notify = notify;
        this.grantValidDays = grantValidDays;
    }

    @Override
    @Transactional
    public int suspendService(Long coachId, String reason, Long operatorId) {
        if (coachId == null) return 0;
        List<GuidanceRelation> list = relations.selectList(Wrappers.<GuidanceRelation>lambdaQuery()
                .eq(GuidanceRelation::getCoachId, coachId)
                .in(GuidanceRelation::getRelationStatus, ACTIVE));
        LocalDateTime now = LocalDateTime.now();
        String why = reason == null || reason.isBlank() ? "管理员停用教练服务" : reason;

        for (GuidanceRelation r : list) {
            String from = r.getRelationStatus();
            if ("RS_04".equals(from) || "RS_06".equals(from)) {
                // 管理动作：RS_06→RS_05 不在用户侧 T-05 允许范围内，强制暂停并审计，不伪装成学员操作。
                r.setRelationStatus("RS_05");
                r.setUpdatedAt(now);
                relations.updateById(r);
                openPause(r.getRelationId(), operatorId, now);
                audit.log(operatorId, "ADMIN", "ADMIN_COACH_SUSPEND", "RELATION",
                        r.getRelationId(), from, "RS_05");
            }
            int frozen = freezeGrants(r.getRelationId(), now);
            if (frozen > 0) {
                audit.log(operatorId, "ADMIN", "ADMIN_GRANT_FREEZE", "RELATION",
                        r.getRelationId(), from + "(" + frozen + "项开启)", "授权冻结至服务恢复");
            }
            String text = "教练服务已停用（" + why + "），指导关系已暂停，数据授权临时冻结；恢复服务后自动解冻。";
            notify.pushTo(r.getStudentId(), "COACH_SERVICE_SUSPENDED", text);
            notify.pushTo(r.getCoachId(), "COACH_SERVICE_SUSPENDED", text);
        }
        return list.size();
    }

    @Override
    @Transactional
    public int resumeService(Long coachId, Long operatorId) {
        if (coachId == null) return 0;
        List<GuidanceRelation> list = relations.selectList(Wrappers.<GuidanceRelation>lambdaQuery()
                .eq(GuidanceRelation::getCoachId, coachId)
                .eq(GuidanceRelation::getRelationStatus, "RS_05"));
        LocalDateTime now = LocalDateTime.now();

        for (GuidanceRelation r : list) {
            r.setRelationStatus("RS_04");
            r.setUpdatedAt(now);
            relations.updateById(r);
            closePause(r.getRelationId(), now);
            audit.log(operatorId, "ADMIN", "ADMIN_COACH_RESUME", "RELATION",
                    r.getRelationId(), "RS_05", "RS_04");

            int restored = grants.update(null, Wrappers.<DataGrant>lambdaUpdate()
                    .eq(DataGrant::getRelationId, r.getRelationId())
                    .eq(DataGrant::getIsGranted, 1)
                    .isNull(DataGrant::getRevokedAt)
                    .set(DataGrant::getValidUntil, now.plusDays(grantValidDays))
                    .set(DataGrant::getUpdatedAt, now));
            if (restored > 0) {
                policy.evict(r.getRelationId());
                audit.log(operatorId, "ADMIN", "ADMIN_GRANT_RESTORE", "RELATION",
                        r.getRelationId(), "授权冻结(" + restored + "项)", "授权顺延 " + grantValidDays + " 天");
            }
            String text = "教练服务已恢复，指导关系与数据授权已自动恢复。";
            notify.pushTo(r.getStudentId(), "COACH_SERVICE_RESUMED", text);
            notify.pushTo(r.getCoachId(), "COACH_SERVICE_RESUMED", text);
        }
        return list.size();
    }

    private void openPause(Long relationId, Long operatorId, LocalDateTime now) {
        if (pauses == null) return;
        RelationPause p = new RelationPause();
        p.setPauseId(SnowflakeId.next());
        p.setRelationId(relationId);
        p.setPauseStart(now);
        p.setOperatorId(operatorId);
        p.setCreatedAt(now);
        p.setUpdatedAt(now);
        pauses.insert(p);
    }

    private void closePause(Long relationId, LocalDateTime now) {
        if (pauses == null) return;
        pauses.update(null, Wrappers.<RelationPause>lambdaUpdate()
                .eq(RelationPause::getRelationId, relationId)
                .isNull(RelationPause::getPauseEnd)
                .set(RelationPause::getPauseEnd, now)
                .set(RelationPause::getUpdatedAt, now));
    }

    /** 冻结：只把有效期压到过去 1 秒，让 GrantPolicy 的 valid_until > now 判定立即失效，不销毁同意记录。
     *  回退 1 秒是因为 MySQL DATETIME(0) 会对毫秒四舍五入，直接写 now 偶尔会存成未来 0.x 秒。 */
    private int freezeGrants(Long relationId, LocalDateTime now) {
        int n = grants.update(null, Wrappers.<DataGrant>lambdaUpdate()
                .eq(DataGrant::getRelationId, relationId)
                .eq(DataGrant::getIsGranted, 1)
                .isNull(DataGrant::getRevokedAt)
                .set(DataGrant::getValidUntil, now.minusSeconds(1))
                .set(DataGrant::getUpdatedAt, now));
        if (n > 0) policy.evict(relationId);
        return n;
    }
}
