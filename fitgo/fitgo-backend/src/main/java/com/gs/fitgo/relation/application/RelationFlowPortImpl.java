package com.gs.fitgo.relation.application;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.common.port.RelationFlowPort;
import com.gs.fitgo.relation.domain.GuidanceRelation;
import com.gs.fitgo.relation.domain.RelationStateMachine;
import com.gs.fitgo.relation.repository.RelationMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;

/** M-03 实现 M-09 流转端口：T-07 进入周期复盘 / T-08 续约。 */
@Service
public class RelationFlowPortImpl implements RelationFlowPort {
    private final RelationMapper relations;
    private final RelationCommandService command;

    public RelationFlowPortImpl(RelationMapper relations, RelationCommandService command) {
        this.relations = relations;
        this.command = command;
    }

    @Override
    @Transactional
    public void enterReview(Long relationId, Long coachId) {
        GuidanceRelation r = need(relationId);
        if (!coachId.equals(r.getCoachId())) throw new BizException(ErrorCode.FORBIDDEN_ROLE);
        RelationStateMachine.requireTransit(r.getRelationStatus(), "RS_06");
        r.setRelationStatus("RS_06");
        r.setUpdatedAt(LocalDateTime.now());
        relations.updateById(r);
    }

    @Override
    public Long renew(Long relationId, Long coachId, Integer nextCycleWeeks) {
        return command.renew(relationId, coachId, nextCycleWeeks);
    }

    private GuidanceRelation need(Long relationId) {
        GuidanceRelation r = relations.selectOne(Wrappers.<GuidanceRelation>lambdaQuery()
                .eq(GuidanceRelation::getRelationId, relationId));
        if (r == null) throw new BizException(ErrorCode.RELATION_INVALID);
        return r;
    }
}
