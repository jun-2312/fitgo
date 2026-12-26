package com.gs.fitgo.review.application;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.gs.fitgo.common.api.dto.EvaluationDTO;
import com.gs.fitgo.common.api.dto.RelationView;
import com.gs.fitgo.common.api.dto.ReviewDTO;
import com.gs.fitgo.common.audit.AuditLogger;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.common.notify.NotifyService;
import com.gs.fitgo.common.port.RelationFlowPort;
import com.gs.fitgo.common.util.SnowflakeId;
import com.gs.fitgo.relation.application.RelationQueryService;
import com.gs.fitgo.review.domain.Evaluation;
import com.gs.fitgo.review.domain.ReviewConclusion;
import com.gs.fitgo.review.repository.EvaluationMapper;
import com.gs.fitgo.review.repository.ReviewConclusionMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 周期复盘结论与教练评价：落库并按「关系 + 周期号」存档（续约后写新周期，不覆盖上一期），
 * 原实现存 Redis 且结论键不含 cycleNo，续约重写会覆盖上一期、365 天过期即丢，管理员也无法查看。
 */
@Service
public class ReviewCommandServiceImpl implements ReviewCommandService {
    private final RelationFlowPort flow;
    private final RelationQueryService relations;
    private final NotifyService notify;
    private final AuditLogger audit;
    private final ReviewConclusionMapper conclusions;
    private final EvaluationMapper evaluations;

    public ReviewCommandServiceImpl(RelationFlowPort flow, RelationQueryService relations,
                                    NotifyService notify, AuditLogger audit,
                                    ReviewConclusionMapper conclusions, EvaluationMapper evaluations) {
        this.flow = flow;
        this.relations = relations;
        this.notify = notify;
        this.audit = audit;
        this.conclusions = conclusions;
        this.evaluations = evaluations;
    }

    @Override
    @Transactional
    public void conclude(Long cycleId, Long coachId, ReviewDTO dto) {
        if (dto == null || dto.getConclusion() == null || dto.getConclusion().isBlank()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "复盘结论必填");
        }
        String content = dto.getConclusion().trim();
        if (content.length() > 2000) {
            throw new BizException(ErrorCode.PARAM_INVALID, "复盘结论最多 2000 字");
        }
        flow.enterReview(cycleId, coachId);   // T-07：RS_04 → RS_06
        RelationView r = relations.findById(cycleId);
        int cycleNo = r == null || r.getCycleNo() == null ? 1 : r.getCycleNo();
        LocalDateTime now = LocalDateTime.now();
        ReviewConclusion row = conclusions.selectOne(Wrappers.<ReviewConclusion>lambdaQuery()
                .eq(ReviewConclusion::getRelationId, cycleId)
                .eq(ReviewConclusion::getCycleNo, cycleNo));
        if (row == null) {
            row = new ReviewConclusion();
            row.setConclusionId(SnowflakeId.next());
            row.setRelationId(cycleId);
            row.setCycleNo(cycleNo);
            row.setCoachId(coachId);
            row.setContent(content);
            row.setCreatedAt(now);
            row.setUpdatedAt(now);
            conclusions.insert(row);
        } else {
            row.setCoachId(coachId);
            row.setContent(content);
            row.setUpdatedAt(now);
            conclusions.updateById(row);
        }
        if (r != null) notify.pushTo(r.getStudentId(), "REVIEW_READY", "教练已提交第 " + cycleNo + " 期周期复盘结论");
        audit.log(coachId, "COACH", "STATUS_CHANGE", "RELATION", cycleId, "RS_04", "RS_06");
    }

    @Override
    @Transactional
    public void evaluate(Long studentId, EvaluationDTO dto) {
        if (dto == null || dto.getRelationId() == null || dto.getScore() == null
                || dto.getScore() < 1 || dto.getScore() > 5) {
            throw new BizException(ErrorCode.PARAM_INVALID, "评分 1-5");
        }
        String content = dto.getContent() == null ? "" : dto.getContent().trim();
        if (content.length() > 1000) throw new BizException(ErrorCode.PARAM_INVALID, "评价最多 1000 字");
        // 归属校验：只允许该关系的学员本人评价自己的教练，避免凭 relationId 跨关系写入。
        RelationView r = relations.findById(dto.getRelationId());
        if (r == null || !studentId.equals(r.getStudentId())) {
            throw new BizException(ErrorCode.FORBIDDEN_ROLE);
        }
        String status = r.getRelationStatus();
        if (!("RS_04".equals(status) || "RS_05".equals(status) || "RS_06".equals(status))) {
            throw new BizException(ErrorCode.STATE_CONFLICT, "只有服务中或复盘阶段的指导关系可以评价教练");
        }
        // 按周期区分：续约后 cycleNo 递增，每轮评价独立保存，后一轮不再覆盖前一轮。
        int cycleNo = r.getCycleNo() == null ? 1 : r.getCycleNo();
        LocalDateTime now = LocalDateTime.now();
        Evaluation row = evaluations.selectOne(Wrappers.<Evaluation>lambdaQuery()
                .eq(Evaluation::getRelationId, dto.getRelationId())
                .eq(Evaluation::getCycleNo, cycleNo));
        if (row == null) {
            row = new Evaluation();
            row.setEvaluationId(SnowflakeId.next());
            row.setRelationId(dto.getRelationId());
            row.setCycleNo(cycleNo);
            row.setStudentId(studentId);
            row.setCoachId(r.getCoachId());
            row.setScore(dto.getScore());
            row.setContent(content.isEmpty() ? null : content);
            row.setCreatedAt(now);
            row.setUpdatedAt(now);
            evaluations.insert(row);
        } else {
            // 同一周期内允许修改评价（覆盖本人本轮评价），跨周期另起一行
            row.setScore(dto.getScore());
            row.setContent(content.isEmpty() ? null : content);
            row.setUpdatedAt(now);
            evaluations.updateById(row);
        }
        notify.pushTo(r.getCoachId(), "EVALUATION", "收到学员评价（" + dto.getScore() + " 星）");
        audit.log(studentId, "STUDENT", "DATA_VIEW", "RELATION", dto.getRelationId(), null,
                "EVALUATION:c" + cycleNo);
    }
}
