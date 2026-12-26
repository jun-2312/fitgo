package com.gs.fitgo.feedback.application;

import com.gs.fitgo.common.api.dto.FeedbackDTO;
import com.gs.fitgo.common.api.dto.QuestionDTO;
import com.gs.fitgo.common.api.dto.RelationView;
import com.gs.fitgo.common.api.dto.ReplyDTO;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.common.notify.NotifyService;
import com.gs.fitgo.common.util.SnowflakeId;
import com.gs.fitgo.feedback.domain.Feedback;
import com.gs.fitgo.feedback.repository.FeedbackMapper;
import com.gs.fitgo.relation.application.RelationQueryService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/** 点评/督促/提问/回复：内容不含个人敏感明细（IDX-07），站内消息兜底可查。 */
@Service
public class FeedbackCommandServiceImpl implements FeedbackCommandService {
    private static final Set<String> REF_TYPES = Set.of("SESSION", "SET", "PLAN", "REPORT");
    private static final Set<String> MSG_TYPES = Set.of("COMMENT", "URGE", "QUESTION", "REPLY");
    private final FeedbackMapper mapper;
    private final RelationQueryService relations;
    private final NotifyService notify;

    public FeedbackCommandServiceImpl(FeedbackMapper mapper, RelationQueryService relations,
                                      NotifyService notify) {
        this.mapper = mapper;
        this.relations = relations;
        this.notify = notify;
    }

    @Override
    @Transactional
    public Long post(Long operatorId, String role, FeedbackDTO dto) {
        if (dto == null) throw new BizException(ErrorCode.PARAM_INVALID);
        check(dto.getContent(), dto.getRefType(), dto.getMsgType());
        // 归属校验：写入互动前确认操作者确实是这段关系的学员或教练本人。
        requireMember(dto.getRelationId(), operatorId, role);
        Feedback f = base(dto.getRelationId(), role, dto.getRefType(), dto.getRefId(),
                dto.getMsgType(), dto.getContent());
        f.setRefId(dto.getRefId() == null ? 0L : dto.getRefId());
        mapper.insert(f);
        notify.pushTo(peer(f), "FEEDBACK", "收到新的" + dto.getMsgType());
        return f.getFeedbackId();
    }

    @Override
    @Transactional
    public Long ask(Long studentId, QuestionDTO dto) {
        if (dto == null) throw new BizException(ErrorCode.PARAM_INVALID);
        check(dto.getContent(), "SESSION", "QUESTION");
        RelationView r = serving(studentId, false);
        Feedback f = base(r.getRelationId(), "STUDENT", "SESSION", 0L, "QUESTION", dto.getContent());
        mapper.insert(f);
        notify.pushTo(r.getCoachId(), "QUESTION", "学员发起提问");
        return f.getFeedbackId();
    }

    @Override
    @Transactional
    public Long reply(Long coachId, Long questionId, ReplyDTO dto) {
        if (dto == null) throw new BizException(ErrorCode.PARAM_INVALID);
        check(dto.getContent(), "SESSION", "REPLY");
        Feedback q = mapper.selectById(questionId);
        if (q == null || !"QUESTION".equals(q.getMsgType())) {
            throw new BizException(ErrorCode.PARAM_INVALID, "提问不存在");
        }
        // 归属校验：只有该提问所在关系的教练本人才能回复，任何教练都能回复任何提问是越权。
        requireMember(q.getRelationId(), coachId, "COACH");
        Feedback f = base(q.getRelationId(), "COACH", "SESSION", questionId, "REPLY", dto.getContent());
        mapper.insert(f);
        notify.pushTo(studentOf(q.getRelationId()), "REPLY", "教练已回复提问");
        return f.getFeedbackId();
    }

    private Feedback base(Long relationId, String role, String refType, Long refId,
                          String msgType, String content) {
        LocalDateTime now = LocalDateTime.now();
        Feedback f = new Feedback();
        f.setFeedbackId(SnowflakeId.next());
        f.setRelationId(relationId);
        f.setSenderRole(role);
        f.setRefType(refType);
        f.setRefId(refId);
        f.setMsgType(msgType);
        f.setContent(content);
        f.setCreatedAt(now);
        f.setUpdatedAt(now);
        return f;
    }

    private void check(String content, String refType, String msgType) {
        if (content == null || content.isBlank() || content.length() > 1000) {
            throw new BizException(ErrorCode.PARAM_INVALID, "内容长度 1-1000");
        }
        if (!REF_TYPES.contains(refType) || !MSG_TYPES.contains(msgType)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "未知引用或消息类型");
        }
    }

    private Long peer(Feedback f) {
        RelationView r = relations.findById(f.getRelationId());
        if (r == null) return null;
        return "COACH".equals(f.getSenderRole()) ? r.getStudentId() : r.getCoachId();
    }

    private Long studentOf(Long relationId) {
        RelationView r = relations.findById(relationId);
        return r == null ? null : r.getStudentId();
    }

    private RelationView serving(Long userId, boolean coach) {
        List<RelationView> rows = coach ? relations.listByCoach(userId) : relations.listByStudent(userId);
        return rows.stream().filter(r -> "RS_04".equals(r.getRelationStatus())
                        || "RS_06".equals(r.getRelationStatus()))
                .findFirst().orElseThrow(() -> new BizException(ErrorCode.RELATION_INVALID));
    }

    /** 操作者必须是该关系的学员或教练本人，且角色与身份匹配，防止跨关系读写互动。 */
    private void requireMember(Long relationId, Long operatorId, String role) {
        if (relationId == null || operatorId == null) throw new BizException(ErrorCode.PARAM_INVALID);
        RelationView r = relations.findById(relationId);
        if (r == null) throw new BizException(ErrorCode.RELATION_INVALID);
        if ("COACH".equals(role)) {
            if (!operatorId.equals(r.getCoachId())) throw new BizException(ErrorCode.FORBIDDEN_ROLE);
        } else if ("STUDENT".equals(role)) {
            if (!operatorId.equals(r.getStudentId())) throw new BizException(ErrorCode.FORBIDDEN_ROLE);
        } else {
            throw new BizException(ErrorCode.FORBIDDEN_ROLE);
        }
    }
}
