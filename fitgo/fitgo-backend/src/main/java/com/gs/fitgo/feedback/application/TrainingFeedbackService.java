package com.gs.fitgo.feedback.application;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.gs.fitgo.common.api.dto.RelationView;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.common.notify.NotifyService;
import com.gs.fitgo.common.port.StudentDirectory;
import com.gs.fitgo.common.util.SnowflakeId;
import com.gs.fitgo.feedback.domain.TrainingFeedback;
import com.gs.fitgo.feedback.repository.TrainingFeedbackMapper;
import com.gs.fitgo.relation.application.RelationQueryService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 训练后反馈闭环：学员上报疲劳/酸痛/疼痛 → 落库并通知教练 → 教练工作台待处理 → 处理（可写回复）。
 */
@Service
public class TrainingFeedbackService {
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    /** 疼痛反馈固定安全提示：只做动作安全边界提醒，不做诊断、不给医疗建议。 */
    public static final String PAIN_SAFETY_TIP =
            "如出现疼痛，请暂停该动作，必要时咨询专业人士；系统与教练的回复仅作训练安排建议，不构成医疗诊断或治疗意见。";
    private final TrainingFeedbackMapper mapper;
    private final RelationQueryService relations;
    private final NotifyService notify;
    private final StudentDirectory students;

    public TrainingFeedbackService(TrainingFeedbackMapper mapper, RelationQueryService relations,
                                   NotifyService notify, StudentDirectory students) {
        this.mapper = mapper;
        this.relations = relations;
        this.notify = notify;
        this.students = students;
    }

    @Transactional
    public Map<String, Object> submit(Long studentId, Map<String, Object> body) {
        if (studentId == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        RelationView rel = relations.listByStudent(studentId).stream()
                .filter(r -> "RS_04".equals(r.getRelationStatus()) || "RS_06".equals(r.getRelationStatus()))
                .findFirst().orElse(null);
        if (rel == null) throw new BizException(ErrorCode.RELATION_INVALID, "当前没有服务中的指导关系，无法提交训练后反馈");
        if (body == null) throw new BizException(ErrorCode.PARAM_INVALID, "缺少反馈内容");

        Integer fatigue = level(body.get("fatigue"), "疲劳度");
        Integer soreness = level(body.get("soreness"), "酸痛度");
        String painParts = text(body.get("painParts"), 100, "疼痛部位");
        String exerciseName = text(body.get("exerciseName"), 80, "相关动作");
        String note = text(body.get("note"), 500, "补充说明");
        if (fatigue == null && soreness == null && painParts == null && exerciseName == null && note == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "请至少填写疲劳、酸痛、疼痛部位、相关动作或补充说明中的一项");
        }
        LocalDateTime now = LocalDateTime.now();
        TrainingFeedback row = new TrainingFeedback();
        row.setFeedbackId(SnowflakeId.next());
        row.setRelationId(rel.getRelationId());
        row.setStudentId(studentId);
        row.setFatigue(fatigue);
        row.setSoreness(soreness);
        row.setPainParts(painParts);
        row.setExerciseName(exerciseName);
        row.setNote(note);
        row.setStatus("PENDING");
        row.setCreatedAt(now);
        row.setUpdatedAt(now);
        mapper.insert(row);

        String name = studentLabel(rel);
        boolean pain = painParts != null;
        StringBuilder msg = new StringBuilder();
        if (pain) msg.append("【疼痛反馈·请优先处理】");
        msg.append(name).append(" 提交训练后反馈：");
        if (fatigue != null) msg.append("疲劳 ").append(fatigue).append("/10 ");
        if (soreness != null) msg.append("酸痛 ").append(soreness).append("/10 ");
        if (painParts != null) msg.append("疼痛：").append(painParts).append(" ");
        if (exerciseName != null) msg.append("相关动作：").append(exerciseName).append(" ");
        if (note != null) msg.append("备注：").append(note.length() > 60 ? note.substring(0, 60) + "…" : note);
        if (pain) msg.append("｜请先提示学员暂停该动作、必要时咨询专业人士");
        notify.pushTo(rel.getCoachId(), "TRAIN_FEEDBACK", msg.toString().trim());

        Map<String, Object> out = view(row);
        out.put("studentName", name);
        return out;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listForCoach(Long coachId, String status, int limit) {
        if (coachId == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        List<RelationView> rels = activeRelations(coachId);
        if (rels.isEmpty()) return List.of();
        Map<Long, RelationView> byId = new LinkedHashMap<>();
        for (RelationView r : rels) byId.put(r.getRelationId(), r);
        String st = status == null || status.isBlank() ? null : status.trim().toUpperCase();
        if (st != null && !"PENDING".equals(st) && !"HANDLED".equals(st)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "status 只能是 PENDING 或 HANDLED");
        }
        int n = Math.min(Math.max(limit, 1), 100);
        List<TrainingFeedback> rows = mapper.selectList(Wrappers.<TrainingFeedback>lambdaQuery()
                .in(TrainingFeedback::getRelationId, byId.keySet())
                .eq(st != null, TrainingFeedback::getStatus, st)
                .orderByDesc(TrainingFeedback::getCreatedAt)
                .last("LIMIT " + n));
        List<Map<String, Object>> out = new ArrayList<>();
        for (TrainingFeedback r : rows) {
            Map<String, Object> v = view(r);
            RelationView rel = byId.get(r.getRelationId());
            if (rel != null) {
                v.put("studentName", studentLabel(rel));
                v.put("relationStatus", rel.getRelationStatus());
            }
            out.add(v);
        }
        return out;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listForStudent(Long studentId, int limit) {
        if (studentId == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        int n = Math.min(Math.max(limit, 1), 50);
        List<TrainingFeedback> rows = mapper.selectList(Wrappers.<TrainingFeedback>lambdaQuery()
                .eq(TrainingFeedback::getStudentId, studentId)
                .orderByDesc(TrainingFeedback::getCreatedAt)
                .last("LIMIT " + n));
        List<Map<String, Object>> out = new ArrayList<>();
        for (TrainingFeedback r : rows) out.add(view(r));
        return out;
    }

    /** 教练名下反馈的待处理 / 已处理计数（工作台页签角标用）。返回 int，避免全局 Long→字符串序列化。 */
    @Transactional(readOnly = true)
    public Map<String, Object> countsForCoach(Long coachId) {
        if (coachId == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        List<RelationView> rels = activeRelations(coachId);
        int pending = 0;
        int handled = 0;
        if (!rels.isEmpty()) {
            List<Long> ids = new ArrayList<>();
            for (RelationView r : rels) ids.add(r.getRelationId());
            pending = count(ids, "PENDING");
            handled = count(ids, "HANDLED");
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("pending", pending);
        out.put("handled", handled);
        return out;
    }

    private int count(List<Long> relationIds, String status) {
        Long n = mapper.selectCount(Wrappers.<TrainingFeedback>lambdaQuery()
                .in(TrainingFeedback::getRelationId, relationIds)
                .eq(TrainingFeedback::getStatus, status));
        return n == null ? 0 : n.intValue();
    }

    @Transactional
    public Map<String, Object> handle(Long coachId, Long feedbackId, String replyRaw) {
        if (coachId == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        TrainingFeedback row = feedbackId == null ? null : mapper.selectById(feedbackId);
        if (row == null) throw new BizException(ErrorCode.PARAM_INVALID, "反馈不存在或已删除");
        RelationView rel = relations.findById(row.getRelationId());
        if (rel == null || !coachId.equals(rel.getCoachId())) {
            throw new BizException(ErrorCode.FORBIDDEN_ROLE, "只能处理自己学员的训练后反馈");
        }
        String reply = replyRaw == null ? null : replyRaw.trim();
        if (reply != null && reply.length() > 500) throw new BizException(ErrorCode.PARAM_INVALID, "回复最多 500 字");
        if (reply != null && reply.isEmpty()) reply = null;
        LocalDateTime now = LocalDateTime.now();
        row.setStatus("HANDLED");
        row.setReply(reply);
        row.setHandledAt(now);
        row.setUpdatedAt(now);
        mapper.updateById(row);

        // 处理结果回推给学员：学员在消息中心、P-29「我的训练后反馈」都能看到教练回复
        Long studentId = row.getStudentId() != null ? row.getStudentId() : rel.getStudentId();
        if (studentId != null) {
            StringBuilder msg = new StringBuilder("教练已处理你的训练后反馈");
            if (reply != null) msg.append("：").append(reply);
            else msg.append("（已查看，未填写补充说明）");
            notify.pushTo(studentId, "TRAIN_FEEDBACK_REPLY", msg.toString());
        }

        Map<String, Object> out = view(row);
        out.put("studentName", studentLabel(rel));
        return out;
    }

    /** 学员展示名：优先账号昵称/姓名，其次关系视图姓名，最后用 ID 后 4 位兜底，避免教练端出现空白姓名。 */
    private String studentLabel(RelationView rel) {
        String name = rel.getStudentId() == null ? null : students.displayName(rel.getStudentId());
        if (name == null || name.isBlank()) name = rel.getStudentName();
        if (name != null && !name.isBlank()) return name;
        String id = String.valueOf(rel.getStudentId() == null ? "" : rel.getStudentId());
        return id.isEmpty() ? "学员" : "学员 " + id.substring(Math.max(0, id.length() - 4));
    }

    private List<RelationView> activeRelations(Long coachId) {
        List<RelationView> out = new ArrayList<>();
        for (RelationView r : relations.listByCoach(coachId)) {
            String s = r.getRelationStatus();
            if ("RS_04".equals(s) || "RS_05".equals(s) || "RS_06".equals(s)) out.add(r);
        }
        return out;
    }

    private static Integer level(Object raw, String label) {
        if (raw == null || String.valueOf(raw).isBlank()) return null;
        int v;
        try {
            v = Integer.parseInt(String.valueOf(raw).trim());
        } catch (NumberFormatException e) {
            throw new BizException(ErrorCode.PARAM_INVALID, label + "需为 1-10 的整数");
        }
        if (v < 1 || v > 10) throw new BizException(ErrorCode.PARAM_INVALID, label + "需在 1-10 之间");
        return v;
    }

    private static String text(Object raw, int max, String label) {
        if (raw == null) return null;
        String s = String.valueOf(raw).trim();
        if (s.isEmpty()) return null;
        if (s.length() > max) throw new BizException(ErrorCode.PARAM_INVALID, label + "最多 " + max + " 个字");
        return s;
    }

    private static Map<String, Object> view(TrainingFeedback r) {
        Map<String, Object> v = new LinkedHashMap<>();
        v.put("feedbackId", r.getFeedbackId());
        v.put("relationId", r.getRelationId());
        v.put("studentId", r.getStudentId());
        v.put("fatigue", r.getFatigue());
        v.put("soreness", r.getSoreness());
        v.put("painParts", r.getPainParts());
        v.put("exerciseName", r.getExerciseName());
        v.put("note", r.getNote());
        v.put("status", r.getStatus());
        v.put("reply", r.getReply());
        v.put("createdAt", r.getCreatedAt() == null ? null : r.getCreatedAt().format(FMT));
        v.put("handledAt", r.getHandledAt() == null ? null : r.getHandledAt().format(FMT));
        // 疼痛安全边界：疼痛部位非空即标为高危反馈，所有反馈都带固定安全提示（不输出医疗建议）
        boolean highRisk = r.getPainParts() != null && !r.getPainParts().isBlank();
        v.put("highRisk", highRisk);
        v.put("safetyTip", PAIN_SAFETY_TIP);
        return v;
    }
}
