package com.gs.fitgo.review.application;

import com.gs.fitgo.checkin.application.CheckinQueryService;
import com.gs.fitgo.common.api.dto.BodyMetricDTO;
import com.gs.fitgo.common.api.dto.DailySetStat;
import com.gs.fitgo.common.api.dto.ProfileDTO;
import com.gs.fitgo.common.api.dto.RelationView;
import com.gs.fitgo.common.api.dto.SetRecordView;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.plan.application.PlanQueryService;
import com.gs.fitgo.profile.application.BodyMetricService;
import com.gs.fitgo.profile.application.ProfileQueryService;
import com.gs.fitgo.relation.application.RelationQueryService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 学员训练档案 / 周报导出（自包含 HTML，可直接打印或存档，不需要外网资源）。 */
@Service
@Transactional(readOnly = true)
public class StudentArchiveService {
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final RelationQueryService relations;
    private final PlanQueryService plans;
    private final CheckinQueryService checkins;
    private final ProfileQueryService profiles;
    private final BodyMetricService metrics;

    public StudentArchiveService(RelationQueryService relations, PlanQueryService plans,
                                 CheckinQueryService checkins, ProfileQueryService profiles,
                                 BodyMetricService metrics) {
        this.relations = relations;
        this.plans = plans;
        this.checkins = checkins;
        this.profiles = profiles;
        this.metrics = metrics;
    }

    /** @return [文件名, HTML 内容] */
    public String[] build(Long studentId, String type, String weekOf) {
        if (studentId == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        boolean archive = "archive".equalsIgnoreCase(type);
        LocalDate today = LocalDate.now();
        LocalDate from;
        LocalDate to;
        String title;
        if (archive) {
            to = today;
            from = today.minusDays(83);
            title = "FitGo 训练档案";
        } else {
            LocalDate ref;
            try {
                ref = weekOf == null || weekOf.isBlank() ? today : LocalDate.parse(weekOf.trim());
            } catch (Exception e) {
                throw new BizException(ErrorCode.PARAM_INVALID, "weekOf 格式应为 yyyy-MM-dd");
            }
            from = ref.with(DayOfWeek.MONDAY);
            to = from.plusDays(6);
            title = "FitGo 训练周报";
        }

        ProfileDTO profile = profiles.myProfile(studentId);
        String name = "学员";
        if (profile != null) {
            if (profile.getRealName() != null && !profile.getRealName().isBlank()) name = profile.getRealName();
            else if (profile.getNickname() != null && !profile.getNickname().isBlank()) name = profile.getNickname();
        }

        List<DailySetStat> daily = checkins.dailyStats(studentId, from, to);
        Map<String, DailySetStat> statMap = new HashMap<>();
        for (DailySetStat s : daily) if (s.getStatDate() != null) statMap.put(s.getStatDate(), s);

        int totalSets = 0;
        double totalVolume = 0;
        double rpeSum = 0;
        int activeDays = 0;
        for (DailySetStat s : daily) {
            int sd = s.getSetsDone() == null ? 0 : s.getSetsDone();
            totalSets += sd;
            if (sd > 0) activeDays++;
            totalVolume += s.getVolumeKg() == null ? 0 : s.getVolumeKg().doubleValue();
            rpeSum += s.getRpeSum() == null ? 0 : s.getRpeSum().doubleValue();
        }
        double avgRpe = totalSets > 0 ? rpeSum / totalSets : 0;

        List<BodyMetricDTO> bodyRows = metrics.range(studentId, from, to);
        RelationView rel = relations.listByStudent(studentId).stream()
                .filter(r -> "RS_04".equals(r.getRelationStatus()) || "RS_06".equals(r.getRelationStatus())
                        || "RS_05".equals(r.getRelationStatus()))
                .findFirst().orElse(null);

        StringBuilder sb = new StringBuilder();
        sb.append("<!DOCTYPE html><html lang=\"zh-CN\"><head><meta charset=\"UTF-8\">")
                .append("<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">")
                .append("<title>").append(esc(title)).append(" - ").append(esc(name)).append("</title><style>")
                .append("body{font-family:-apple-system,'Segoe UI','Microsoft YaHei',sans-serif;color:#1F2421;background:#F7F4EC;margin:0;padding:28px;line-height:1.6}")
                .append(".wrap{max-width:860px;margin:0 auto;background:#fff;border-radius:16px;padding:28px 30px;box-shadow:0 8px 28px rgba(16,24,40,.08)}")
                .append("h1{font-size:24px;margin:0 0 4px}h2{font-size:16px;margin:26px 0 10px;padding-left:10px;border-left:4px solid #FF5A1F}")
                .append(".meta{color:#6B7280;font-size:12.5px;margin-bottom:16px}")
                .append(".cards{display:grid;grid-template-columns:repeat(auto-fit,minmax(130px,1fr));gap:10px}")
                .append(".card{background:#FFF7F2;border:1px solid #FFE1D1;border-radius:12px;padding:10px 14px}")
                .append(".card .k{font-size:12px;color:#6B7280}.card .v{font-size:20px;font-weight:700;color:#D9480F}")
                .append("table{width:100%;border-collapse:collapse;font-size:13px;margin-top:6px}")
                .append("th,td{border:1px solid #EAE5DB;padding:7px 9px;text-align:left;vertical-align:top}")
                .append("th{background:#F7F4EC;font-weight:600;color:#4B5563}")
                .append(".day{background:#FAF8F3;font-weight:600}.muted{color:#6B7280;font-size:12px}")
                .append("ul{margin:4px 0 0 18px;padding:0}.note{background:#FFF7F2;border:1px dashed #FFC9AD;border-radius:10px;padding:10px 14px;font-size:12.5px;color:#7C4A2D;margin-top:18px}")
                .append("@page{size:A4;margin:12mm 10mm}")
                .append("@media print{body{background:#fff;padding:0;-webkit-print-color-adjust:exact;print-color-adjust:exact}")
                .append(".wrap{box-shadow:none;padding:0;max-width:none;border-radius:0}h1{font-size:20px}h2{margin-top:18px;page-break-after:avoid}")
                .append("tr,.note{page-break-inside:avoid}.cards{grid-template-columns:repeat(4,1fr)}th{background:#F7F4EC !important}}")
                .append("</style></head><body><div class=\"wrap\">")
                .append("<h1>").append(esc(title)).append("</h1>")
                .append("<div class=\"meta\">学员：").append(esc(name))
                .append(" ｜ 统计周期：").append(from.format(DAY)).append(" ~ ").append(to.format(DAY))
                .append(" ｜ 生成时间：").append(LocalDateTime.now().format(TS)).append("</div>");

        sb.append("<div class=\"cards\">")
                .append(card("打卡天数", String.valueOf(activeDays)))
                .append(card("完成组数", String.valueOf(totalSets)))
                .append(card("训练容量", round0(totalVolume) + " kg"))
                .append(card("平均 RPE", totalSets > 0 ? String.format("%.1f", avgRpe) : "—"))
                .append("</div>");

        if (rel != null && rel.getStartedAt() != null) {
            sb.append("<div class=\"meta\" style=\"margin-top:10px\">指导关系：").append(esc(rel.getRelationStatus()))
                    .append(" ｜ 开始于 ").append(esc(rel.getStartedAt().length() > 10 ? rel.getStartedAt().substring(0, 10) : rel.getStartedAt()))
                    .append(" ｜ 第 ").append(rel.getCycleNo() == null ? 1 : rel.getCycleNo()).append(" 周期</div>");
        }

        sb.append("<h2>每日训练明细</h2>");
        Set<String> dates = new LinkedHashSet<>();
        if (archive) {
            for (DailySetStat s : daily) if (s.getSetsDone() != null && s.getSetsDone() > 0) dates.add(s.getStatDate());
        } else {
            for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) dates.add(d.format(DAY));
        }
        if (dates.isEmpty()) {
            sb.append("<p class=\"muted\">本周期暂无打卡记录。</p>");
        } else {
            sb.append("<table><thead><tr><th style=\"width:110px\">日期</th><th>训练内容（动作 / 组次 重量×次数 @RPE）</th><th style=\"width:96px\">当日容量</th></tr></thead><tbody>");
            for (String date : dates) {
                DailySetStat st = statMap.get(date);
                List<SetRecordView> rows = checkins.detail(studentId, date);
                int sets = st == null || st.getSetsDone() == null ? 0 : st.getSetsDone();
                double vol = st == null || st.getVolumeKg() == null ? 0 : st.getVolumeKg().doubleValue();
                if (rows.isEmpty()) {
                    sb.append("<tr><td>").append(esc(date)).append("</td><td class=\"muted\">休息 / 未打卡</td><td>—</td></tr>");
                    continue;
                }
                Set<Long> itemIds = new LinkedHashSet<>();
                for (SetRecordView r : rows) if (r.getPlanExerciseId() != null) itemIds.add(r.getPlanExerciseId());
                Map<Long, String> names = plans.exerciseNames(itemIds);
                Map<String, List<SetRecordView>> grouped = new LinkedHashMap<>();
                for (SetRecordView r : rows) {
                    String ex = r.getActualExercise() != null && !r.getActualExercise().isBlank()
                            ? r.getActualExercise()
                            : (r.getPlanExerciseId() == null ? null : names.get(r.getPlanExerciseId()));
                    if (ex == null || ex.isBlank()) ex = "训练动作";
                    grouped.computeIfAbsent(ex, k -> new ArrayList<>()).add(r);
                }
                StringBuilder content = new StringBuilder();
                for (Map.Entry<String, List<SetRecordView>> e : grouped.entrySet()) {
                    content.append("<div><b>").append(esc(e.getKey())).append("</b><ul>");
                    for (SetRecordView r : e.getValue()) {
                        content.append("<li>第 ").append(r.getSetNo() == null ? "?" : r.getSetNo()).append(" 组：")
                                .append(r.getWeightKg() == null ? "0" : r.getWeightKg().stripTrailingZeros().toPlainString()).append(" kg × ")
                                .append(r.getReps() == null ? 0 : r.getReps()).append(" 次 @ RPE ")
                                .append(r.getRpe() == null ? "—" : r.getRpe().stripTrailingZeros().toPlainString());
                        if (r.getPhotoUrl() != null) content.append(" <span class=\"muted\">（含影像凭证）</span>");
                        content.append("</li>");
                    }
                    content.append("</ul></div>");
                }
                sb.append("<tr><td>").append(esc(date)).append("</td><td>").append(content).append("</td><td>")
                        .append(round0(vol)).append(" kg<br><span class=\"muted\">").append(sets).append(" 组</span></td></tr>");
            }
            sb.append("</tbody></table>");
        }

        sb.append("<h2>身体数据</h2>");
        if (bodyRows.isEmpty()) {
            sb.append("<p class=\"muted\">本周期未记录体重 / 体脂 / 围度。</p>");
        } else {
            sb.append("<table><thead><tr><th>日期</th><th>体重 kg</th><th>体脂 %</th><th>腰围</th><th>胸围</th><th>臀围</th><th>上臂围</th><th>大腿围</th><th>备注</th></tr></thead><tbody>");
            for (BodyMetricDTO m : bodyRows) {
                sb.append("<tr><td>").append(esc(m.getRecordDate())).append("</td><td>").append(num(m.getWeightKg()))
                        .append("</td><td>").append(num(m.getBodyFatPct())).append("</td><td>").append(num(m.getWaistCm()))
                        .append("</td><td>").append(num(m.getChestCm())).append("</td><td>").append(num(m.getHipCm()))
                        .append("</td><td>").append(num(m.getArmCm())).append("</td><td>").append(num(m.getThighCm()))
                        .append("</td><td>").append(esc(m.getNote() == null ? "—" : m.getNote())).append("</td></tr>");
            }
            sb.append("</tbody></table>");
        }

        sb.append("<div class=\"note\">本档案由 FitGo 根据打卡与身体记录自动生成，仅作训练记录与沟通参考，不构成医疗诊断或处方；")
                .append("如有疼痛或不适请及时与教练沟通，必要时咨询专业人士。</div>");
        sb.append("</div></body></html>");

        String file = "fitgo-" + (archive ? "archive" : "weekly") + "-" + to.format(DAY) + ".html";
        return new String[]{file, sb.toString()};
    }

    private static String card(String k, String v) {
        return "<div class=\"card\"><div class=\"k\">" + esc(k) + "</div><div class=\"v\">" + esc(v) + "</div></div>";
    }

    private static String num(BigDecimal v) {
        return v == null ? "—" : v.stripTrailingZeros().toPlainString();
    }

    private static String round0(double v) {
        return BigDecimal.valueOf(v).setScale(0, RoundingMode.HALF_UP).toPlainString();
    }

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }
}
