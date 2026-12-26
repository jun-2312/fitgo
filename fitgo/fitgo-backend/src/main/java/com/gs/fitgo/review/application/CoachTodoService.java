package com.gs.fitgo.review.application;

import com.gs.fitgo.checkin.application.CheckinQueryService;
import com.gs.fitgo.common.annotation.GrantType;
import com.gs.fitgo.common.api.dto.BodyMetricDTO;
import com.gs.fitgo.common.api.dto.GrantItemDTO;
import com.gs.fitgo.common.api.dto.RelationView;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.common.port.StudentDirectory;
import com.gs.fitgo.feedback.application.FeedbackQueryService;
import com.gs.fitgo.profile.application.BodyMetricService;
import com.gs.fitgo.relation.application.RelationQueryService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 教练待办中心：工作台首屏汇总最需要教练马上处理的事项，并按紧急度排序：
 * 疼痛反馈（最高）→ 其他待处理反馈 → 授权 3 天内到期 → 连续 ≥3 天未打卡 → 近 7 天有新身体数据。
 * 只读聚合，全部走各模块 Application 接口，且身体数据仅在学员已授权 PROFILE_BODY 时读取。
 */
@Service
@Transactional(readOnly = true)
public class CoachTodoService {
    /** 连续未打卡告警阈值（天）。 */
    static final int NO_CHECKIN_DAYS = 3;
    /** 授权到期提醒窗口（天）。 */
    static final int GRANT_EXPIRE_DAYS = 3;
    /** 新身体数据观察窗口（天，含今天）。 */
    static final int NEW_METRIC_DAYS = 7;
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final RelationQueryService relations;
    private final FeedbackQueryService feedbacks;
    private final CheckinQueryService checkins;
    private final BodyMetricService metrics;
    private final StudentDirectory directory;

    public CoachTodoService(RelationQueryService relations, FeedbackQueryService feedbacks,
                            CheckinQueryService checkins, BodyMetricService metrics,
                            StudentDirectory directory) {
        this.relations = relations;
        this.feedbacks = feedbacks;
        this.checkins = checkins;
        this.metrics = metrics;
        this.directory = directory;
    }

    public Map<String, Object> todo(Long coachId) {
        if (coachId == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        LocalDate today = LocalDate.now();
        List<RelationView> rels = new ArrayList<>();
        for (RelationView r : relations.listByCoach(coachId)) {
            String st = r.getRelationStatus();
            if ("RS_04".equals(st) || "RS_05".equals(st) || "RS_06".equals(st)) rels.add(r);
        }

        List<Map<String, Object>> items = new ArrayList<>();
        int painCount = 0;
        int fbCount = 0;

        // 1) 待处理训练后反馈：疼痛反馈单列且优先（安全边界）
        List<Map<String, Object>> painItems = new ArrayList<>();
        List<Map<String, Object>> fbItems = new ArrayList<>();
        for (Map<String, Object> f : feedbacks.pendingTrainingFeedback(coachId)) {
            Map<String, Object> s = new LinkedHashMap<>();
            s.put("relationId", f.get("relationId"));
            s.put("studentName", f.get("studentName"));
            s.put("feedbackId", f.get("feedbackId"));
            s.put("painParts", f.get("painParts"));
            s.put("exerciseName", f.get("exerciseName"));
            s.put("createdAt", f.get("createdAt"));
            if (Boolean.TRUE.equals(f.get("highRisk"))) {
                painItems.add(s);
                painCount++;
            } else {
                fbItems.add(s);
                fbCount++;
            }
        }
        if (!painItems.isEmpty()) {
            Map<String, Object> first = painItems.get(0);
            String desc = "首位：" + text(first.get("studentName"), "学员")
                    + (first.get("painParts") != null ? " · 疼痛部位 " + first.get("painParts") : "")
                    + (first.get("exerciseName") != null ? " · 动作 " + first.get("exerciseName") : "")
                    + "；请先提示暂停该动作、必要时咨询专业人士";
            items.add(item("PAIN_FEEDBACK", 100, painItems.size(), "feedback",
                    painItems.size() + " 条疼痛反馈待处理", desc, painItems));
        }
        if (!fbItems.isEmpty()) {
            items.add(item("FEEDBACK", 90, fbItems.size(), "feedback",
                    fbItems.size() + " 条训练后反馈待处理", "学员上报了疲劳 / 酸痛 / 备注，点开即可查看并回复", fbItems));
        }

        // 2) 授权将到期（3 天内）：到期后对应数据不再可见，需提醒续期
        List<Map<String, Object>> grants = new ArrayList<>();
        for (RelationView r : rels) {
            String st = r.getRelationStatus();
            if (!"RS_04".equals(st) && !"RS_06".equals(st)) continue;
            List<GrantItemDTO> gs = relations.listGrants(r.getRelationId());
            if (gs == null) continue;
            for (GrantItemDTO g : gs) {
                if (!Boolean.TRUE.equals(g.getIsGranted()) || g.getValidUntil() == null) continue;
                LocalDate until = date10(g.getValidUntil());
                if (until == null) continue;
                long left = ChronoUnit.DAYS.between(today, until);
                if (left < 0 || left > GRANT_EXPIRE_DAYS) continue;
                Map<String, Object> s = new LinkedHashMap<>();
                s.put("relationId", r.getRelationId());
                s.put("studentName", displayName(r));
                s.put("grantType", g.getGrantType());
                s.put("grantLabel", grantLabel(g.getGrantType()));
                s.put("validUntil", until.toString());
                s.put("daysLeft", (int) left);
                grants.add(s);
            }
        }
        grants.sort(Comparator.comparingInt(m -> ((Number) m.get("daysLeft")).intValue()));
        if (!grants.isEmpty()) {
            Map<String, Object> first = grants.get(0);
            items.add(item("GRANT_EXPIRING", 80, grants.size(), "relation",
                    grants.size() + " 项数据授权 " + GRANT_EXPIRE_DAYS + " 天内到期",
                    "最近：" + first.get("studentName") + " · " + first.get("grantLabel")
                            + "（" + first.get("validUntil") + " 到期），到期后对应数据不可查看",
                    grants));
        }

        // 3) 连续未打卡（≥3 天）：暂停中的关系不计入，避免把暂停期算成缺练
        List<Map<String, Object>> inactive = new ArrayList<>();
        for (RelationView r : rels) {
            String st = r.getRelationStatus();
            if (!"RS_04".equals(st) && !"RS_06".equals(st)) continue;
            LocalDate last = lastActiveDate(r);
            if (last == null) continue;
            long days = ChronoUnit.DAYS.between(last, today);
            if (days < NO_CHECKIN_DAYS) continue;
            Map<String, Object> s = new LinkedHashMap<>();
            s.put("relationId", r.getRelationId());
            s.put("studentName", displayName(r));
            s.put("lastCheckinDate", r.getLastCheckinDate());
            s.put("days", (int) days);
            s.put("relationStatus", st);
            inactive.add(s);
        }
        inactive.sort((a, b) -> Integer.compare(((Number) b.get("days")).intValue(), ((Number) a.get("days")).intValue()));
        if (!inactive.isEmpty()) {
            Map<String, Object> first = inactive.get(0);
            items.add(item("NO_CHECKIN", 70, inactive.size(), "student",
                    inactive.size() + " 名学员已 " + NO_CHECKIN_DAYS + " 天以上未打卡",
                    "最久：" + first.get("studentName") + "（已 " + first.get("days") + " 天）", inactive));
        }

        // 4) 新身体数据（近 7 天）：仅在学员已授权 PROFILE_BODY 时读取
        List<Map<String, Object>> newMetrics = new ArrayList<>();
        LocalDate from = today.minusDays(NEW_METRIC_DAYS - 1L);
        for (RelationView r : rels) {
            String st = r.getRelationStatus();
            if (!"RS_04".equals(st) && !"RS_06".equals(st)) continue;
            if (!relations.isGranted(r.getRelationId(), GrantType.PROFILE_BODY)) continue;
            List<BodyMetricDTO> ms = metrics.range(r.getStudentId(), from, today);
            if (ms == null || ms.isEmpty()) continue;
            BodyMetricDTO latest = ms.get(ms.size() - 1);
            Map<String, Object> s = new LinkedHashMap<>();
            s.put("relationId", r.getRelationId());
            s.put("studentName", displayName(r));
            s.put("lastDate", latest.getRecordDate());
            s.put("count", ms.size());
            s.put("summary", metricSummary(latest));
            newMetrics.add(s);
        }
        if (!newMetrics.isEmpty()) {
            Map<String, Object> first = newMetrics.get(0);
            items.add(item("NEW_METRIC", 60, newMetrics.size(), "student",
                    newMetrics.size() + " 名学员有新身体数据",
                    "最近：" + first.get("studentName") + " · " + first.get("lastDate")
                            + (first.get("summary") != null ? " · " + first.get("summary") : ""),
                    newMetrics));
        }

        items.sort((a, b) -> Integer.compare(((Number) b.get("priority")).intValue(), ((Number) a.get("priority")).intValue()));

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("pendingFeedback", painCount + fbCount);
        summary.put("painFeedback", painCount);
        summary.put("expiringGrants", grants.size());
        summary.put("inactiveStudents", inactive.size());
        summary.put("newMetrics", newMetrics.size());

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("generatedAt", LocalDateTime.now().format(FMT));
        out.put("total", painCount + fbCount + grants.size() + inactive.size() + newMetrics.size());
        out.put("summary", summary);
        out.put("items", items);
        return out;
    }

    private static Map<String, Object> item(String type, int priority, int count, String action,
                                            String title, String desc, List<Map<String, Object>> students) {
        Map<String, Object> it = new LinkedHashMap<>();
        it.put("type", type);
        it.put("priority", priority);
        it.put("count", count);
        it.put("action", action);
        it.put("title", title);
        it.put("desc", desc);
        it.put("students", students);
        return it;
    }

    private LocalDate lastActiveDate(RelationView r) {
        LocalDate last = date10(checkins.lastCheckinDate(r.getStudentId()));
        if (last == null) last = date10(r.getLastCheckinDate());
        if (last == null) last = date10(r.getStartedAt());
        if (last == null) last = date10(r.getCreatedAt());
        return last;
    }

    private static LocalDate date10(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            return LocalDate.parse(raw.trim().length() >= 10 ? raw.trim().substring(0, 10) : raw.trim());
        } catch (Exception e) {
            return null;
        }
    }

    private static String grantLabel(String grantType) {
        if (grantType == null) return "数据授权";
        return switch (grantType) {
            case "PROFILE_BODY" -> "个人画像与体测数据";
            case "PLAN_SCHEDULE" -> "训练计划与日课";
            case "CHECKIN_DETAIL" -> "打卡明细";
            case "BODY_REPORT" -> "身体指标报告";
            default -> grantType;
        };
    }

    private static String metricSummary(BodyMetricDTO m) {
        List<String> parts = new ArrayList<>();
        if (m.getWeightKg() != null) parts.add("体重 " + trim(m.getWeightKg()) + "kg");
        if (m.getBodyFatPct() != null) parts.add("体脂 " + trim(m.getBodyFatPct()) + "%");
        if (m.getWaistCm() != null) parts.add("腰围 " + trim(m.getWaistCm()) + "cm");
        return parts.isEmpty() ? null : String.join(" / ", parts);
    }

    private static String trim(BigDecimal v) {
        return v.stripTrailingZeros().toPlainString();
    }

    private static String text(Object v, String fallback) {
        String s = v == null ? null : String.valueOf(v);
        return s == null || s.isBlank() ? fallback : s;
    }

    /** 学员展示名：账号昵称/姓名 → 关系视图姓名 → ID 后 4 位兜底。 */
    private String displayName(RelationView rel) {
        String name = rel.getStudentId() == null ? null : directory.displayName(rel.getStudentId());
        if (name == null || name.isBlank()) name = rel.getStudentName();
        if (name != null && !name.isBlank()) return name;
        String id = String.valueOf(rel.getStudentId() == null ? "" : rel.getStudentId());
        return id.isEmpty() ? "学员" : "学员 " + id.substring(Math.max(0, id.length() - 4));
    }
}
