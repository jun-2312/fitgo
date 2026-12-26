package com.gs.fitgo.relation.application;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.gs.fitgo.common.annotation.GrantType;
import com.gs.fitgo.common.api.dto.GrantItemDTO;
import com.gs.fitgo.common.api.dto.PauseIntervalView;
import com.gs.fitgo.common.api.dto.RelationView;
import com.gs.fitgo.relation.domain.DataGrant;
import com.gs.fitgo.relation.domain.GuidanceRelation;
import com.gs.fitgo.relation.domain.RelationPause;
import com.gs.fitgo.relation.repository.GrantMapper;
import com.gs.fitgo.relation.repository.RelationMapper;
import com.gs.fitgo.relation.repository.RelationPauseMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class RelationQueryServiceImpl implements RelationQueryService {
    private final RelationMapper relations;
    private final GrantMapper grants;
    /** 可选注入：单测手工构造时不传，暂停区间视为空。 */
    private RelationPauseMapper pauses;

    public RelationQueryServiceImpl(RelationMapper relations, GrantMapper grants) {
        this.relations = relations;
        this.grants = grants;
    }

    @Autowired(required = false)
    public void setPauseMapper(RelationPauseMapper pauses) {
        this.pauses = pauses;
    }

    @Override
    public RelationView findServing(Long coachId, Long studentId) {
        GuidanceRelation r = relations.selectOne(Wrappers.<GuidanceRelation>lambdaQuery()
                .eq(GuidanceRelation::getCoachId, coachId)
                .eq(GuidanceRelation::getStudentId, studentId)
                .in(GuidanceRelation::getRelationStatus, List.of("RS_04", "RS_06")));
        return r == null ? null : view(r);
    }

    @Override
    public RelationView findById(Long relationId) {
        GuidanceRelation r = relationId == null ? null : relations.selectById(relationId);
        return r == null ? null : view(r);
    }

    @Override
    public List<RelationView> listByStudent(Long studentId) {
        return views(relations.selectList(Wrappers.<GuidanceRelation>lambdaQuery()
                .eq(GuidanceRelation::getStudentId, studentId)
                .orderByDesc(GuidanceRelation::getCreatedAt)));
    }

    @Override
    public List<RelationView> listByCoach(Long coachId) {
        return views(relations.selectList(Wrappers.<GuidanceRelation>lambdaQuery()
                .eq(GuidanceRelation::getCoachId, coachId)
                .orderByDesc(GuidanceRelation::getCreatedAt)));
    }

    @Override
    public List<RelationView> listByStatus(List<String> statuses) {
        if (statuses == null || statuses.isEmpty()) return List.of();
        return views(relations.selectList(Wrappers.<GuidanceRelation>lambdaQuery()
                .in(GuidanceRelation::getRelationStatus, statuses)
                .orderByAsc(GuidanceRelation::getRelationId)));
    }

    @Override
    public List<GrantItemDTO> listGrants(Long relationId) {
        List<GrantItemDTO> out = new ArrayList<>();
        if (relationId == null) return out;
        for (DataGrant g : grants.selectList(Wrappers.<DataGrant>lambdaQuery()
                .eq(DataGrant::getRelationId, relationId))) {
            GrantItemDTO d = new GrantItemDTO();
            d.setGrantType(g.getGrantType());
            d.setIsGranted(g.getIsGranted() != null && g.getIsGranted() == 1 && g.getRevokedAt() == null
                    && (g.getValidUntil() == null || g.getValidUntil().isAfter(LocalDateTime.now())));
            d.setConsentTextVer(g.getConsentTextVer());
            d.setValidUntil(g.getValidUntil() == null ? "" : g.getValidUntil().toString());
            out.add(d);
        }
        return out;
    }

    @Override
    public boolean isGranted(Long relationId, GrantType type) {
        if (relationId == null || type == null) return false;
        DataGrant g = grants.selectOne(Wrappers.<DataGrant>lambdaQuery()
                .eq(DataGrant::getRelationId, relationId)
                .eq(DataGrant::getGrantType, type.name())
                .eq(DataGrant::getIsGranted, 1)
                .isNull(DataGrant::getRevokedAt)
                .gt(DataGrant::getValidUntil, LocalDateTime.now()));
        return g != null;
    }

    @Override
    public List<PauseIntervalView> pauseIntervals(Long relationId) {
        if (relationId == null || pauses == null) return List.of();
        return toIntervals(pauses.selectList(Wrappers.<RelationPause>lambdaQuery()
                .eq(RelationPause::getRelationId, relationId)
                .orderByAsc(RelationPause::getPauseStart)));
    }

    @Override
    public List<PauseIntervalView> pauseIntervalsOfStudent(Long studentId) {
        if (studentId == null || pauses == null) return List.of();
        List<GuidanceRelation> rels = relations.selectList(Wrappers.<GuidanceRelation>lambdaQuery()
                .eq(GuidanceRelation::getStudentId, studentId));
        if (rels == null || rels.isEmpty()) return List.of();
        List<Long> ids = new ArrayList<>();
        for (GuidanceRelation r : rels) if (r.getRelationId() != null) ids.add(r.getRelationId());
        if (ids.isEmpty()) return List.of();
        return toIntervals(pauses.selectList(Wrappers.<RelationPause>lambdaQuery()
                .in(RelationPause::getRelationId, ids)
                .orderByAsc(RelationPause::getPauseStart)));
    }

    private static List<PauseIntervalView> toIntervals(List<RelationPause> rows) {
        List<PauseIntervalView> out = new ArrayList<>();
        if (rows == null) return out;
        for (RelationPause p : rows) {
            if (p == null || p.getPauseStart() == null) continue;
            out.add(new PauseIntervalView(p.getPauseStart(), p.getPauseEnd()));
        }
        return out;
    }

    private List<RelationView> views(List<GuidanceRelation> rows) {
        List<RelationView> out = new ArrayList<>();
        for (GuidanceRelation r : rows) out.add(view(r));
        return out;
    }

    static RelationView view(GuidanceRelation r) {
        RelationView v = new RelationView();
        v.setRelationId(r.getRelationId());
        v.setStudentId(r.getStudentId());
        v.setCoachId(r.getCoachId());
        v.setRelationStatus(r.getRelationStatus());
        v.setSourceType(r.getSourceType());
        v.setCycleNo(r.getCycleNo());
        v.setStartedAt(r.getStartedAt() == null ? "" : r.getStartedAt().toString());
        v.setEndedAt(r.getEndedAt() == null ? "" : r.getEndedAt().toString());
        v.setEndReason(r.getEndReason());
        v.setCreatedAt(r.getCreatedAt() == null ? "" : r.getCreatedAt().toString());
        return v;
    }
}
