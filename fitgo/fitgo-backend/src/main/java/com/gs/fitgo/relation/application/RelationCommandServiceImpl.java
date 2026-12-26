package com.gs.fitgo.relation.application;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.gs.fitgo.common.annotation.GrantType;
import com.gs.fitgo.common.api.dto.CoachView;
import com.gs.fitgo.common.api.dto.ConfirmDTO;
import com.gs.fitgo.common.api.dto.GrantItemDTO;
import com.gs.fitgo.common.api.dto.GrantSubmitDTO;
import com.gs.fitgo.common.api.dto.RelationApplyDTO;
import com.gs.fitgo.common.audit.AuditLogger;
import com.gs.fitgo.common.event.DomainEventPublisher;
import com.gs.fitgo.common.event.GrantChangedEvent;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.common.port.CoachDirectory;
import com.gs.fitgo.common.notify.NotifyService;
import com.gs.fitgo.common.port.GrantPolicy;
import com.gs.fitgo.common.util.DesensitizeUtil;
import com.gs.fitgo.common.util.SnowflakeId;
import com.gs.fitgo.relation.domain.DataGrant;
import com.gs.fitgo.relation.domain.GuidanceRelation;
import com.gs.fitgo.relation.domain.RelationPause;
import com.gs.fitgo.relation.domain.RelationStateMachine;
import com.gs.fitgo.relation.domain.RelationStatus;
import com.gs.fitgo.relation.repository.GrantMapper;
import com.gs.fitgo.relation.repository.RelationMapper;
import com.gs.fitgo.relation.repository.RelationPauseMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 训练关系 + 逐项授权事务；C3 名额、授权撤销 1 s 生效、T-04/06/07/10 审计在此收口。 */
@Service
public class RelationCommandServiceImpl implements RelationCommandService {
    private final RelationMapper relations;
    private final GrantMapper grants;
    private final CoachDirectory coaches;
    private final GrantPolicy policy;
    private final DomainEventPublisher events;
    private final AuditLogger audit;
    private final NotifyService notify;
    private final int capacity;
    private final int grantValidDays;
    /** 可选注入：暂停区间记录表（单测手工构造时不传则跳过记录，不影响状态流转）。 */
    private RelationPauseMapper pauses;

    @Autowired(required = false)
    public void setPauseMapper(RelationPauseMapper pauses) {
        this.pauses = pauses;
    }

    public RelationCommandServiceImpl(RelationMapper relations, GrantMapper grants,
                                      CoachDirectory coaches, GrantPolicy policy,
                                      DomainEventPublisher events, AuditLogger audit, NotifyService notify,
                                      @Value("${fitgo.limit.capacity}") int capacity,
                                      @Value("${fitgo.limit.grant-valid-days}") int grantValidDays) {
        this.relations = relations;
        this.grants = grants;
        this.coaches = coaches;
        this.policy = policy;
        this.events = events;
        this.audit = audit;
        this.notify = notify;
        this.capacity = capacity;
        this.grantValidDays = grantValidDays;
    }

    @Override
    @Transactional
    public Long apply(Long operatorId, String role, RelationApplyDTO dto) {
        if (dto == null || dto.getCoachId() == null) throw new BizException(ErrorCode.PARAM_INVALID);
        boolean coachApply = "COACH".equals(role);
        if (!coachApply && !"STUDENT".equals(role)) throw new BizException(ErrorCode.FORBIDDEN_ROLE);
        String sourceType = dto.getSourceType() == null || dto.getSourceType().isBlank()
                ? (coachApply ? "COACH_INVITE" : "STUDENT_APPLY") : dto.getSourceType();
        Long studentId = coachApply ? dto.getStudentId() : operatorId;
        Long coachId = coachApply ? operatorId : dto.getCoachId();
        if (studentId == null) throw new BizException(ErrorCode.PARAM_INVALID, "缺少学员标识");
        if (!"STUDENT_APPLY".equals(sourceType) && !"COACH_INVITE".equals(sourceType)) {
            throw new BizException(ErrorCode.PARAM_INVALID);
        }
        LocalDateTime now = LocalDateTime.now();
        List<GuidanceRelation> active = relations.selectList(Wrappers.<GuidanceRelation>lambdaQuery()
                .eq(GuidanceRelation::getStudentId, studentId)
                .in(GuidanceRelation::getRelationStatus,
                        List.of("RS_02", "RS_03", "RS_04", "RS_05", "RS_06")));
        if (active != null && !active.isEmpty()) {
            boolean blocked = false;
            for (GuidanceRelation old : active) {
                // 「僵尸关系」：四项授权全部关闭后，教练看不到数据、学员又换不了教练；
                // 在申请新指导关系时自动收口释放名额，避免状态机死锁。
                String s = old.getRelationStatus();
                if (("RS_04".equals(s) || "RS_05".equals(s) || "RS_06".equals(s))
                        && countGranted(old.getRelationId()) == 0) {
                    endZombieRelation(old, operatorId, role, now);
                } else {
                    blocked = true;
                }
            }
            if (blocked) throw new BizException(ErrorCode.STATE_CONFLICT, "已有进行中的指导关系");
        }
        CoachView coach = coaches.find(coachId);
        if (coach == null || !"AVAILABLE".equals(coach.getServiceStatus())) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "教练暂不可接收");
        }
        GuidanceRelation r = new GuidanceRelation();
        r.setRelationId(SnowflakeId.next());
        r.setStudentId(studentId);
        r.setCoachId(coachId);
        r.setRelationStatus("RS_02");
        r.setSourceType(sourceType);
        r.setApplicantConfirmedAt(now);   // 发起人先行确认
        r.setCycleNo(1);
        r.setCreatedAt(now);
        r.setUpdatedAt(now);
        relations.insert(r);
        initGrants(r.getRelationId(), studentId, now);  // IDX-06 同事务
        audit.log(operatorId, role, "STATUS_CHANGE", "RELATION", r.getRelationId(), "RS_01", "RS_02");
        return r.getRelationId();
    }

    @Override
    @Transactional
    public void confirm(Long relationId, Long operatorId, String role, ConfirmDTO dto) {
        GuidanceRelation r = need(relationId);
        requireMember(r, operatorId);
        if (dto == null || !Boolean.TRUE.equals(dto.getAgree())) {
            // 拒绝 / 撤回：申请阶段（RS_02）任一方明确不同意即结束关系，不再需要对方同意。
            // 否则「不想接受这个学员/教练」时申请会一直挂在 RS_02，既不能确认也不能解绑。
            if (!"RS_02".equals(r.getRelationStatus())) {
                throw new BizException(ErrorCode.STATE_CONFLICT, "当前关系不在申请阶段，无法拒绝或撤回");
            }
            RelationStateMachine.requireTransit(r.getRelationStatus(), "RS_07");
            boolean applicantIsStudent = "STUDENT_APPLY".equals(r.getSourceType());
            boolean operatorIsStudent = "STUDENT".equals(role);
            boolean isApplicant = (applicantIsStudent && operatorIsStudent)
                    || (!applicantIsStudent && "COACH".equals(role));
            String endReason = isApplicant ? "申请方撤回" : "对方拒绝";
            LocalDateTime now = LocalDateTime.now();
            guardedUpdate(r, "RS_02", w -> w
                    .set(GuidanceRelation::getRelationStatus, "RS_07")
                    .set(GuidanceRelation::getEndedAt, now)
                    .set(GuidanceRelation::getEndReason, endReason));
            r.setRelationStatus("RS_07");
            r.setEndedAt(now);
            r.setEndReason(endReason);
            r.setUpdatedAt(now);
            Long other = operatorId.equals(r.getStudentId()) ? r.getCoachId() : r.getStudentId();
            notify.pushTo(other, "RELATION_REJECT", isApplicant ? "对方撤回了一条绑定申请" : "对方拒绝了绑定申请");
            audit.log(operatorId, role, "STATUS_CHANGE", "RELATION", relationId, "RS_02", "RS_07");
            return;
        }
        if (!"RS_02".equals(r.getRelationStatus())) throw new BizException(ErrorCode.STATE_CONFLICT);
        boolean applicantIsStudent = "STUDENT_APPLY".equals(r.getSourceType());
        boolean operatorIsStudent = "STUDENT".equals(role);
        boolean isApplicant = (applicantIsStudent && operatorIsStudent)
                || (!applicantIsStudent && "COACH".equals(role));
        if (isApplicant) {
            if (!operatorId.equals(applicantIsStudent ? r.getStudentId() : r.getCoachId())) {
                throw new BizException(ErrorCode.FORBIDDEN_ROLE);
            }
        } else {
            if (!operatorId.equals(applicantIsStudent ? r.getCoachId() : r.getStudentId())) {
                throw new BizException(ErrorCode.FORBIDDEN_ROLE);
            }
        }
        LocalDateTime now = LocalDateTime.now();
        if (!isApplicant) {
            r.setInviteeConfirmedAt(now);
        }
        String targetStatus = "RS_02";
        if (r.getApplicantConfirmedAt() != null && r.getInviteeConfirmedAt() != null) {
            RelationStateMachine.requireTransit(r.getRelationStatus(), "RS_03");
            targetStatus = "RS_03";
        }
        final String to = targetStatus;
        final LocalDateTime confirmedAt = r.getInviteeConfirmedAt();
        guardedUpdate(r, "RS_02", w -> {
            if (confirmedAt != null) w.set(GuidanceRelation::getInviteeConfirmedAt, confirmedAt);
            if ("RS_03".equals(to)) w.set(GuidanceRelation::getRelationStatus, "RS_03");
        });
        r.setRelationStatus(targetStatus);
        r.setUpdatedAt(now);
        audit.log(operatorId, role, "STATUS_CHANGE", "RELATION", relationId, "RS_02", targetStatus);
    }

    @Override
    @Transactional
    public Map<String, Object> submitGrants(Long relationId, Long studentId, GrantSubmitDTO dto) {
        GuidanceRelation r = need(relationId);
        requireGrantMutable(r);
        if (!studentId.equals(r.getStudentId())) throw new BizException(ErrorCode.FORBIDDEN_ROLE);
        if (dto == null || dto.getGrants() == null || dto.getGrants().isEmpty()) {
            throw new BizException(ErrorCode.PARAM_INVALID);
        }
        LocalDateTime now = LocalDateTime.now();
        int granted = 0;
        for (GrantItemDTO item : dto.getGrants()) {
            GrantType type;
            try {
                type = GrantType.valueOf(item.getGrantType());
            } catch (Exception e) {
                throw new BizException(ErrorCode.PARAM_INVALID, "未知的授权项");
            }
            if (item.getConsentTextVer() == null || item.getConsentTextVer().isBlank()) {
                throw new BizException(ErrorCode.PARAM_INVALID, "每项授权需单独确认同意文本版本");
            }
            DataGrant g = grants.selectOne(Wrappers.<DataGrant>lambdaQuery()
                    .eq(DataGrant::getRelationId, relationId)
                    .eq(DataGrant::getGrantType, type.name()));
            if (g == null) throw new BizException(ErrorCode.STATE_CONFLICT, "授权项未初始化");
            boolean open = Boolean.TRUE.equals(item.getIsGranted());
            // 已开启且未到期：本次只是重新确认同意文本，不能靠反复提交无限续期，
            // 保留原截止时间；只有新开启/已过期或显式指定有效期时才重新计时。
            boolean stillOpen = open && g.getIsGranted() != null && g.getIsGranted() == 1
                    && g.getRevokedAt() == null
                    && g.getValidUntil() != null && g.getValidUntil().isAfter(now);
            LocalDateTime until;
            if (item.getValidUntil() != null && !item.getValidUntil().isBlank()) {
                LocalDateTime parsed = parseValidUntil(item.getValidUntil());
                LocalDateTime max = now.plusDays(grantValidDays);
                if (parsed.isAfter(max)) throw new BizException(ErrorCode.PARAM_INVALID, "授权有效期不得超过 90 天");
                until = parsed.isBefore(now) ? max : parsed;
            } else if (stillOpen) {
                until = g.getValidUntil();
            } else {
                until = now.plusDays(grantValidDays);
            }
            g.setIsGranted(open ? 1 : 0);
            g.setConsentTextVer(item.getConsentTextVer());
            g.setConsentDigest(DesensitizeUtil.digest(type.name() + ":" + item.getConsentTextVer()));
            g.setGrantedAt(open && !stillOpen ? now : g.getGrantedAt());
            g.setRevokedAt(open ? null : now);
            g.setValidUntil(until);
            g.setOperatorId(studentId);   // 操作人必须为学员本人
            g.setUpdatedAt(now);
            // 注意：MyBatis-Plus updateById 默认跳过 null 字段。重新开启时 revoked_at 要清空，
            // 若沿用 updateById 会保留旧的撤销时间，导致查询/鉴权仍判为「已撤销」（撤销后再开启仍显示关闭）。
            // 因此这里用显式 SET，把 revoked_at 真正置为 NULL。
            grants.update(null, Wrappers.<DataGrant>lambdaUpdate()
                    .eq(DataGrant::getGrantId, g.getGrantId())
                    .set(DataGrant::getIsGranted, g.getIsGranted())
                    .set(DataGrant::getConsentTextVer, g.getConsentTextVer())
                    .set(DataGrant::getConsentDigest, g.getConsentDigest())
                    .set(DataGrant::getGrantedAt, g.getGrantedAt())
                    .set(open, DataGrant::getRevokedAt, null)
                    .set(!open, DataGrant::getRevokedAt, now)
                    .set(DataGrant::getValidUntil, g.getValidUntil())
                    .set(DataGrant::getOperatorId, studentId)
                    .set(DataGrant::getUpdatedAt, now));
            if (open) granted++;
            policy.evict(relationId);     // 撤销 ≤1 s 生效
            events.publish(new GrantChangedEvent(relationId, type, open));
            audit.log(studentId, "STUDENT", open ? "GRANT_OPEN" : "GRANT_REVOKE",
                    "GRANT", g.getGrantId(), open ? "0" : "1", open ? "1" : "0");
        }
        // T-04：RS_03 且有授权项开启 → 进入 RS_04 服务中，同时执行 C3 名额判定
        if ("RS_03".equals(r.getRelationStatus()) && granted > 0) {
            RelationStateMachine.requireTransit(r.getRelationStatus(), "RS_04");
            if (!coaches.reserveCapacity(r.getCoachId(), capacity)) {
                throw new BizException(ErrorCode.COACH_CAPACITY_FULL);
            }
            guardedUpdate(r, "RS_03", w -> w
                    .set(GuidanceRelation::getRelationStatus, "RS_04")
                    .set(GuidanceRelation::getStartedAt, now));
            r.setRelationStatus("RS_04");
            r.setStartedAt(now);
            r.setUpdatedAt(now);
            audit.log(studentId, "STUDENT", "STATUS_CHANGE", "RELATION", relationId, "RS_03", "RS_04");
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("relationId", relationId);
        out.put("submitted", dto.getGrants().size());
        out.put("grantedCount", countGranted(relationId));
        out.put("relationStatus", r.getRelationStatus());
        return out;
    }

    @Override
    @Transactional
    public void revokeGrant(Long relationId, Long studentId, String type) {
        GuidanceRelation r = need(relationId);
        requireGrantMutable(r);
        if (!studentId.equals(r.getStudentId())) throw new BizException(ErrorCode.FORBIDDEN_ROLE);
        GrantType gt;
        try { gt = GrantType.valueOf(type); }
        catch (Exception e) { throw new BizException(ErrorCode.PARAM_INVALID, "未知的授权项"); }
        DataGrant g = grants.selectOne(Wrappers.<DataGrant>lambdaQuery()
                .eq(DataGrant::getRelationId, relationId).eq(DataGrant::getGrantType, gt.name()));
        if (g == null) throw new BizException(ErrorCode.STATE_CONFLICT);
        LocalDateTime now = LocalDateTime.now();
        g.setIsGranted(0);
        g.setRevokedAt(now);
        g.setOperatorId(studentId);
        g.setUpdatedAt(now);
        grants.updateById(g);
        policy.evict(relationId);
        events.publish(new GrantChangedEvent(relationId, gt, false));
        audit.log(studentId, "STUDENT", "GRANT_REVOKE", "GRANT", g.getGrantId(), "1", "0");
        if (countGranted(relationId) == 0 && "RS_04".equals(r.getRelationStatus())) {
            notify.pushTo(studentId, "GRANT_ALL_REVOKED",
                    "四项数据授权已全部关闭，教练暂不可查看你的数据；如需更换教练可直接申请新指导关系");
            notify.pushTo(r.getCoachId(), "GRANT_ALL_REVOKED", "学员已关闭全部数据授权，暂不可查看其数据");
        }
    }

    /** 收口「授权全关但关系仍在服务中」的僵尸关系：解绑、关授权、释放名额并写审计。 */
    private void endZombieRelation(GuidanceRelation r, Long operatorId, String role, LocalDateTime now) {
        String from = r.getRelationStatus();
        guardedUpdate(r, from, w -> w
                .set(GuidanceRelation::getRelationStatus, "RS_07")
                .set(GuidanceRelation::getEndedAt, now)
                .set(GuidanceRelation::getEndReason, "四项数据授权全部关闭，申请新指导关系时自动结束"));
        closePause(r.getRelationId(), now);
        for (DataGrant g : grants.selectList(Wrappers.<DataGrant>lambdaQuery()
                .eq(DataGrant::getRelationId, r.getRelationId()))) {
            g.setIsGranted(0);
            g.setRevokedAt(now);
            g.setOperatorId(operatorId);
            g.setUpdatedAt(now);
            grants.updateById(g);
            events.publish(new GrantChangedEvent(r.getRelationId(), GrantType.valueOf(g.getGrantType()), false));
        }
        policy.evict(r.getRelationId());
        coaches.releaseCapacity(r.getCoachId());
        audit.log(operatorId, role, "STATUS_CHANGE", "RELATION", r.getRelationId(), from, "RS_07");
    }

    @Override
    @Transactional
    public void unbind(Long relationId, Long operatorId, String role, String endReason) {
        GuidanceRelation r = need(relationId);
        // 安全边界：解绑会清空四类授权、释放教练名额，属破坏性操作。
        // 必须为关系内的学员或教练本人，防止任意登录用户凭 relationId 解绑他人关系。
        requireMember(r, operatorId);
        if (endReason == null || endReason.isBlank()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "解绑时终止原因必填");
        }
        String from = r.getRelationStatus();
        // 允许解绑的状态：RS_02 撤销申请、RS_03 确认后未开始服务、RS_04/05/06 服务中/暂停/复盘。
        // 其余状态（RS_01 未绑定、RS_07 已解绑）给出可读提示，避免前端只看到笼统的「状态冲突」。
        if (!RelationStateMachine.canTransit(from, "RS_07")) {
            throw new BizException(ErrorCode.STATE_CONFLICT,
                    "当前关系状态为「" + statusLabel(from) + "」，不支持解绑"
                            + ("RS_07".equals(from) ? "（关系已结束，无需重复操作）" : ""));
        }
        LocalDateTime now = LocalDateTime.now();
        guardedUpdate(r, from, w -> w
                .set(GuidanceRelation::getRelationStatus, "RS_07")
                .set(GuidanceRelation::getEndedAt, now)
                .set(GuidanceRelation::getEndReason, endReason));
        closePause(relationId, now);   // 暂停中直接解绑：补记恢复时刻，避免暂停区间一直敞开
        r.setRelationStatus("RS_07");
        r.setEndedAt(now);
        r.setEndReason(endReason);
        r.setUpdatedAt(now);
        // 回收全部授权（IDX-06 同事务），照片链接随 CHECKIN_DETAIL 撤销失效
        for (DataGrant g : grants.selectList(Wrappers.<DataGrant>lambdaQuery()
                .eq(DataGrant::getRelationId, relationId))) {
            g.setIsGranted(0);
            g.setRevokedAt(now);
            g.setOperatorId(operatorId);
            g.setUpdatedAt(now);
            grants.updateById(g);
            events.publish(new GrantChangedEvent(relationId, GrantType.valueOf(g.getGrantType()), false));
        }
        policy.evict(relationId);
        // RS_04/RS_05/RS_06 都占用教练名额（暂停 RS_05 不清名额、恢复也不重复 reserve），
        // 因此这三种状态解绑都要释放；只按 isServing(RS_04/RS_06) 判断会让暂停后解绑的名额永久泄漏。
        if ("RS_04".equals(from) || "RS_05".equals(from) || "RS_06".equals(from)) {
            coaches.releaseCapacity(r.getCoachId());
        }
        audit.log(operatorId, role, "STATUS_CHANGE", "RELATION", relationId, from, "RS_07");
    }

    @Override
    @Transactional
    public Long renew(Long relationId, Long coachId, Integer nextCycleWeeks) {
        GuidanceRelation r = need(relationId);
        if (!coachId.equals(r.getCoachId())) throw new BizException(ErrorCode.FORBIDDEN_ROLE);
        // 状态机只允许 RS_06（周期复盘）→ RS_04。给出可操作的提示，而不是笼统的「请刷新」。
        String from = r.getRelationStatus();
        if (!"RS_06".equals(from)) {
            String hint = "RS_04".equals(from) ? "当前是「服务中」，请先提交复盘结论进入「周期复盘」后再续约"
                    : "当前状态不可续约（" + from + "），只有「周期复盘」可续约";
            throw new BizException(ErrorCode.STATE_CONFLICT, hint);
        }
        LocalDateTime now = LocalDateTime.now();
        int nextCycle = r.getCycleNo() == null ? 2 : r.getCycleNo() + 1;
        // 单条条件更新同时写入新周期、状态与开始时间，并把上一轮的 ended_at 显式置 NULL
        // （updateById 会跳过 null 字段）；条件是「仍为 RS_06」，并发续约只会成功一次。
        guardedUpdate(r, "RS_06", w -> w
                .set(GuidanceRelation::getRelationStatus, "RS_04")
                .set(GuidanceRelation::getCycleNo, nextCycle)
                .set(GuidanceRelation::getStartedAt, now)
                .set(GuidanceRelation::getEndedAt, null));
        r.setRelationStatus("RS_04");
        r.setCycleNo(nextCycle);
        r.setStartedAt(now);
        r.setEndedAt(null);
        r.setUpdatedAt(now);
        // 续约不自动顺延授权：数据授权必须由学员本人逐项重新同意（默认全关、最长 90 天），
        // 教练续约后提示学员到「数据授权」页确认新一轮授权；已过期的授权不会被静默续期。
        policy.evict(relationId);
        notify.pushTo(r.getStudentId(), "GRANT_RENEW",
                "教练已续约进入第 " + r.getCycleNo() + " 期，请到「数据授权」页确认新一轮授权是否继续开启");
        audit.log(coachId, "COACH", "STATUS_CHANGE", "RELATION", relationId, "RS_06", "RS_04");
        return r.getRelationId();
    }

    @Override
    @Transactional
    public void pause(Long relationId, Long operatorId, String role) {
        GuidanceRelation r = need(relationId);
        requireMember(r, operatorId);
        String from = r.getRelationStatus();
        RelationStateMachine.requireTransit(from, "RS_05");
        LocalDateTime now = LocalDateTime.now();
        guardedUpdate(r, from, w -> w.set(GuidanceRelation::getRelationStatus, "RS_05"));
        r.setRelationStatus("RS_05");
        r.setUpdatedAt(now);
        openPause(relationId, operatorId, now);   // 记录暂停起点，供复盘剔除暂停期应练量
        policy.evict(relationId);   // 暂停后教练端立即按无授权访问处理
        Long other = operatorId.equals(r.getStudentId()) ? r.getCoachId() : r.getStudentId();
        notify.pushTo(other, "RELATION_PAUSE", "指导关系已暂停，恢复后继续服务");
        audit.log(operatorId, role, "STATUS_CHANGE", "RELATION", relationId, from, "RS_05");
    }

    @Override
    @Transactional
    public void resume(Long relationId, Long operatorId, String role) {
        GuidanceRelation r = need(relationId);
        requireMember(r, operatorId);
        String from = r.getRelationStatus();
        if (!"RS_05".equals(from)) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "只有暂停中的关系可以恢复");
        }
        RelationStateMachine.requireTransit(from, "RS_04");
        LocalDateTime now = LocalDateTime.now();
        guardedUpdate(r, "RS_05", w -> w.set(GuidanceRelation::getRelationStatus, "RS_04"));
        r.setRelationStatus("RS_04");
        r.setUpdatedAt(now);
        closePause(relationId, now);   // 记录暂停终点：恢复当日整天仍按暂停日豁免
        policy.evict(relationId);
        Long other = operatorId.equals(r.getStudentId()) ? r.getCoachId() : r.getStudentId();
        notify.pushTo(other, "RELATION_RESUME", "指导关系已恢复，继续服务");
        audit.log(operatorId, role, "STATUS_CHANGE", "RELATION", relationId, from, "RS_04");
    }

    /**
     * 带原状态条件的更新：只有数据库中的关系仍为 expectedFrom 时才写入，
     * 防止并发双击/两个客户端同时操作导致重复迁移、重复审计和重复通知。
     * 影响行数为 0 说明状态已被其它请求改动，直接报状态冲突让前端刷新。
     */
    private void guardedUpdate(GuidanceRelation r, String expectedFrom,
                               java.util.function.Consumer<com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<GuidanceRelation>> setter) {
        com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<GuidanceRelation> w =
                Wrappers.<GuidanceRelation>lambdaUpdate()
                        .eq(GuidanceRelation::getRelationId, r.getRelationId())
                        .eq(GuidanceRelation::getRelationStatus, expectedFrom);
        setter.accept(w);
        w.set(GuidanceRelation::getUpdatedAt, LocalDateTime.now());
        int n = relations.update(null, w);
        if (n <= 0) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "关系状态已发生变化，请刷新后重试");
        }
    }

    /** 暂停起点落库（与状态迁移同事务，迁移失败不会留下孤立区间）。 */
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

    /** 关闭该关系全部未结束的暂停区间（恢复、解绑或管理员恢复服务时调用）。 */
    private void closePause(Long relationId, LocalDateTime now) {
        if (pauses == null) return;
        pauses.update(null, Wrappers.<RelationPause>lambdaUpdate()
                .eq(RelationPause::getRelationId, relationId)
                .isNull(RelationPause::getPauseEnd)
                .set(RelationPause::getPauseEnd, now)
                .set(RelationPause::getUpdatedAt, now));
    }

    /** 授权变更仅允许 RS_03 授权达成至 RS_06 周期复盘期间；RS_02 未确认 / RS_07 已结束禁止写入。 */
    private void requireGrantMutable(GuidanceRelation r) {
        String s = r.getRelationStatus();
        if (!("RS_03".equals(s) || "RS_04".equals(s) || "RS_05".equals(s) || "RS_06".equals(s))) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "关系未达成或已结束，不可变更授权");
        }
    }

    /** 操作者必须是本关系的学员或教练本人，否则 40302。 */
    private void requireMember(GuidanceRelation r, Long operatorId) {
        if (operatorId == null
                || (!operatorId.equals(r.getStudentId()) && !operatorId.equals(r.getCoachId()))) {
            throw new BizException(ErrorCode.FORBIDDEN_ROLE);
        }
    }

    private GuidanceRelation need(Long relationId) {
        GuidanceRelation r = relationId == null ? null : relations.selectById(relationId);
        if (r == null) throw new BizException(ErrorCode.RELATION_INVALID);
        return r;
    }

    /** 状态码转中文标签，用于错误提示（未知码原样返回）。 */
    private String statusLabel(String code) {
        if (code == null) return "未绑定";
        try { return RelationStatus.valueOf(code).getLabel(); }
        catch (IllegalArgumentException e) { return code; }
    }

    private void initGrants(Long relationId, Long studentId, LocalDateTime now) {
        for (GrantType t : GrantType.values()) {
            DataGrant g = new DataGrant();
            g.setGrantId(SnowflakeId.next());
            g.setRelationId(relationId);
            g.setGrantType(t.name());
            g.setIsGranted(0);                     // 默认全关
            g.setConsentTextVer("v1.0");
            g.setValidUntil(now.plusDays(grantValidDays));
            g.setConsentDigest(DesensitizeUtil.digest(t.name() + ":v1.0"));
            g.setOperatorId(studentId);
            g.setCreatedAt(now);
            g.setUpdatedAt(now);
            grants.insert(g);
        }
    }

    private long countGranted(Long relationId) {
        Long n = grants.selectCount(Wrappers.<DataGrant>lambdaQuery()
                .eq(DataGrant::getRelationId, relationId)
                .eq(DataGrant::getIsGranted, 1)
                .isNull(DataGrant::getRevokedAt)
                .gt(DataGrant::getValidUntil, LocalDateTime.now()));
        return n == null ? 0 : n;
    }

    /**
     * 解析授权有效截止时间：兼容「yyyy-MM-dd」（按当日 23:59:59 计）与「yyyy-MM-dd HH:mm[:ss]」。
     * 无法解析时按参数错误返回，避免历史写法差异导致 500。
     */
    private LocalDateTime parseValidUntil(String raw) {
        String v = raw == null ? "" : raw.trim();
        try {
            if (v.length() == 10) return java.time.LocalDate.parse(v).atTime(23, 59, 59);
            String iso = v.replace(' ', 'T');
            if (iso.length() == 16) iso = iso + ":00";
            return LocalDateTime.parse(iso);
        } catch (java.time.format.DateTimeParseException e) {
            throw new BizException(ErrorCode.PARAM_INVALID, "授权有效期格式应为 yyyy-MM-dd 或 yyyy-MM-dd HH:mm:ss");
        }
    }
}
