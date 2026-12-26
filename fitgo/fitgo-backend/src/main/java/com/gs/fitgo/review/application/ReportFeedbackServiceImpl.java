package com.gs.fitgo.review.application;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.gs.fitgo.common.api.dto.RelationView;
import com.gs.fitgo.common.api.dto.ReportFeedbackDTO;
import com.gs.fitgo.common.api.dto.ReportFeedbackView;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.common.notify.NotifyService;
import com.gs.fitgo.common.util.SnowflakeId;
import com.gs.fitgo.relation.application.RelationQueryService;
import com.gs.fitgo.review.domain.ReportFeedback;
import com.gs.fitgo.review.repository.ReportFeedbackMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** M-07 报告批注与主观反馈的读写实现。 */
@Service
@Transactional(readOnly = true)
public class ReportFeedbackServiceImpl implements ReportFeedbackService {

    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final Set<String> SERVING = Set.of("RS_04", "RS_06");

    private final ReportFeedbackMapper mapper;
    private final RelationQueryService relations;
    private final NotifyService notify;

    public ReportFeedbackServiceImpl(ReportFeedbackMapper mapper, RelationQueryService relations,
                                     NotifyService notify) {
        this.mapper = mapper;
        this.relations = relations;
        this.notify = notify;
    }

    @Override
    public List<ReportFeedbackView> list(Long relationId, Long cycleId) {
        Long rel = cycleId == null ? relationId : cycleId;
        if (rel == null) return new ArrayList<>();
        List<ReportFeedbackView> out = new ArrayList<>();
        for (ReportFeedback r : mapper.selectList(Wrappers.<ReportFeedback>lambdaQuery()
                .eq(ReportFeedback::getRelationId, rel)
                .orderByAsc(ReportFeedback::getCreatedAt))) {
            out.add(view(r));
        }
        return out;
    }

    @Override
    @Transactional
    public ReportFeedbackView saveCoachNote(Long coachId, Long cycleId, ReportFeedbackDTO dto) {
        RelationView rel = servingRelation(coachId, cycleId, "COACH");
        String content = dto == null || dto.getContent() == null ? "" : dto.getContent().trim();
        if (content.isEmpty()) throw new BizException(ErrorCode.PARAM_INVALID, "批注内容不能为空");
        if (content.length() > 500) throw new BizException(ErrorCode.PARAM_INVALID, "批注不超过 500 字");
        ReportFeedbackView saved = view(insert(rel.getRelationId(), coachId, "COACH", dto, content));
        // 教练批注学员必须能「收到」：站内消息推给学员，内容不泄密（只给摘要，全文在报告页）
        notify.pushTo(rel.getStudentId(), "COACH_NOTE",
                "教练对你的阶段报告有新批注：" + brief(content));
        return saved;
    }

    @Override
    @Transactional
    public ReportFeedbackView saveSelfReport(Long studentId, Long cycleId, ReportFeedbackDTO dto) {
        RelationView rel = servingRelation(studentId, cycleId, "STUDENT");
        if (dto == null) throw new BizException(ErrorCode.PARAM_INVALID, "反馈内容不能为空");
        String content = dto.getContent() == null ? "" : dto.getContent().trim();
        if (content.length() > 500) throw new BizException(ErrorCode.PARAM_INVALID, "文字反馈不超过 500 字");
        boolean empty = content.isEmpty() && dto.getFatigue() == null && dto.getSoreness() == null
                && dto.getSleepHours() == null && (dto.getPainParts() == null || dto.getPainParts().isBlank());
        if (empty) throw new BizException(ErrorCode.PARAM_INVALID, "至少填写一项主观感受");
        if (dto.getFatigue() != null && (dto.getFatigue() < 1 || dto.getFatigue() > 10))
            throw new BizException(ErrorCode.PARAM_INVALID, "疲劳程度取 1-10");
        if (dto.getSoreness() != null && (dto.getSoreness() < 1 || dto.getSoreness() > 10))
            throw new BizException(ErrorCode.PARAM_INVALID, "酸痛程度取 1-10");
        if (dto.getSleepHours() != null && (dto.getSleepHours() < 0 || dto.getSleepHours() > 24))
            throw new BizException(ErrorCode.PARAM_INVALID, "睡眠时长为 0-24 小时");
        if (dto.getPainParts() != null && dto.getPainParts().length() > 100)
            throw new BizException(ErrorCode.PARAM_INVALID, "疼痛部位不超过 100 字");
        ReportFeedbackView saved = view(insert(rel.getRelationId(), studentId, "STUDENT", dto, content));
        notify.pushTo(rel.getCoachId(), "SELF_REPORT", "学员提交了本期主观反馈：" + brief(content));
        return saved;
    }

    /** 归属校验：只有该关系的教练/学员本人能写，且关系必须在服务中或周期复盘。 */
    private RelationView servingRelation(Long userId, Long cycleId, String role) {
        if (cycleId == null) throw new BizException(ErrorCode.PARAM_INVALID, "缺少报告标识");
        RelationView rel = relations.findById(cycleId);
        if (rel == null || !SERVING.contains(rel.getRelationStatus()))
            throw new BizException(ErrorCode.RELATION_INVALID, "报告对应的关系不在服务中");
        Long owner = "COACH".equals(role) ? rel.getCoachId() : rel.getStudentId();
        if (!userId.equals(owner)) throw new BizException(ErrorCode.FORBIDDEN_ROLE, "只有该关系的本人可以提交");
        return rel;
    }

    /** 通知里只放摘要，避免把整段反馈灌进消息列表。 */
    private static String brief(String content) {
        if (content == null || content.isBlank()) return "（无文字，含量化指标）";
        String v = content.trim().replaceAll("\\s+", " ");
        return v.length() > 40 ? v.substring(0, 40) + "…" : v;
    }

    private ReportFeedback insert(Long relationId, Long authorId, String role, ReportFeedbackDTO dto, String content) {
        ReportFeedback row = new ReportFeedback();
        row.setFeedbackId(SnowflakeId.next());
        row.setRelationId(relationId);
        row.setCycleId(relationId);
        row.setAuthorRole(role);
        row.setAuthorId(authorId);
        if ("STUDENT".equals(role)) {
            row.setFatigue(dto.getFatigue());
            row.setSoreness(dto.getSoreness());
            row.setSleepHours(dto.getSleepHours() == null ? null
                    : BigDecimal.valueOf(dto.getSleepHours()).setScale(1, java.math.RoundingMode.HALF_UP));
            row.setPainParts(dto.getPainParts() == null ? null : dto.getPainParts().trim());
        }
        row.setContent(content);
        row.setCreatedAt(LocalDateTime.now());
        mapper.insert(row);
        return row;
    }

    static ReportFeedbackView view(ReportFeedback r) {
        ReportFeedbackView v = new ReportFeedbackView();
        v.setFeedbackId(r.getFeedbackId());
        v.setAuthorRole(r.getAuthorRole());
        v.setFatigue(r.getFatigue());
        v.setSoreness(r.getSoreness());
        v.setSleepHours(r.getSleepHours() == null ? null : r.getSleepHours().doubleValue());
        v.setPainParts(r.getPainParts());
        v.setContent(r.getContent());
        v.setCreatedAt(r.getCreatedAt() == null ? "" : r.getCreatedAt().format(TS));
        return v;
    }
}
