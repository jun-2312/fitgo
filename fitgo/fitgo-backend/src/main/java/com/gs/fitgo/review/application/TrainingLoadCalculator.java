package com.gs.fitgo.review.application;

import com.gs.fitgo.common.api.dto.DailySetStat;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 训练负荷与恢复度计算（纯函数，便于单测）：
 * - 按自然周（周一起）汇总组数/容量/训练天数/平均 RPE；
 * - 急性负荷 = 近 7 天容量，慢性周均 = 近 28 天容量 / 4，负荷比 = 急性 / 慢性；
 * - 负荷比 ≥1.5 或近 7 天有疼痛上报 → HIGH，建议本轮加大减载；<0.8 → LOW；其余 OK；
 * - 近 28 天数据积累不足 28 天时不判定 HIGH / LOW，返回 COLLECTING 与「数据积累中（x/28 天）」，
 *   避免样本太少时把刚开始记录或停练一段时间的学员误判为负荷过高／过低（疼痛上报仍直接 HIGH）。
 */
public final class TrainingLoadCalculator {
    /** 负荷比观察窗与最少需要积累的数据天数（28 天完整慢性基线）。 */
    public static final int DATA_WINDOW_DAYS = 28;
    public static final int DATA_DAYS_NEEDED = 28;

    private TrainingLoadCalculator() {}

    public static Map<String, Object> calculate(List<DailySetStat> daily, int painReports, int weeks, LocalDate today) {
        int wks = Math.min(Math.max(weeks, 4), 16);
        Map<String, DailySetStat> byDate = new HashMap<>();
        if (daily != null) {
            for (DailySetStat s : daily) if (s != null && s.getStatDate() != null) byDate.put(s.getStatDate(), s);
        }
        LocalDate monday = today.with(DayOfWeek.MONDAY);
        LocalDate firstMonday = monday.minusWeeks(wks - 1L);

        List<Map<String, Object>> weekRows = new ArrayList<>();
        for (int i = 0; i < wks; i++) {
            LocalDate start = firstMonday.plusWeeks(i);
            LocalDate end = start.plusDays(6);
            int sets = 0;
            int days = 0;
            double volume = 0;
            double rpeSum = 0;
            for (LocalDate d = start; !d.isAfter(end) && !d.isAfter(today); d = d.plusDays(1)) {
                DailySetStat s = byDate.get(d.toString());
                if (s == null) continue;
                int sd = s.getSetsDone() == null ? 0 : s.getSetsDone();
                sets += sd;
                if (sd > 0) days++;
                volume += s.getVolumeKg() == null ? 0 : s.getVolumeKg().doubleValue();
                rpeSum += s.getRpeSum() == null ? 0 : s.getRpeSum().doubleValue();
            }
            Map<String, Object> w = new LinkedHashMap<>();
            w.put("weekNo", i + 1);
            w.put("startDate", start.toString());
            w.put("endDate", end.toString());
            w.put("sets", sets);
            w.put("volumeKg", round1(volume));
            w.put("trainingDays", days);
            w.put("avgRpe", sets > 0 ? round1(rpeSum / sets) : null);
            weekRows.add(w);
        }

        double acute = 0;
        double total28 = 0;
        int sets7 = 0;
        int days7 = 0;
        double rpe7 = 0;
        LocalDate windowStart = today.minusDays(DATA_WINDOW_DAYS - 1L);
        LocalDate earliest = null;
        for (Map.Entry<String, DailySetStat> e : byDate.entrySet()) {
            LocalDate d;
            try { d = LocalDate.parse(e.getKey()); } catch (Exception ex) { continue; }
            DailySetStat s = e.getValue();
            double v = s.getVolumeKg() == null ? 0 : s.getVolumeKg().doubleValue();
            if (d.isAfter(today)) continue;
            if (!d.isBefore(windowStart) && (earliest == null || d.isBefore(earliest))) earliest = d;
            if (!d.isBefore(today.minusDays(27))) total28 += v;
            if (!d.isBefore(today.minusDays(6))) {
                acute += v;
                int sd = s.getSetsDone() == null ? 0 : s.getSetsDone();
                sets7 += sd;
                if (sd > 0) days7++;
                rpe7 += s.getRpeSum() == null ? 0 : s.getRpeSum().doubleValue();
            }
        }
        // 数据积累天数：观察窗内最早一条记录距今天数（含两端），最多 28 天；无记录为 0
        int dataDays = earliest == null ? 0
                : (int) Math.min(DATA_WINDOW_DAYS, java.time.temporal.ChronoUnit.DAYS.between(earliest, today) + 1);
        boolean enoughData = dataDays >= DATA_DAYS_NEEDED;
        double chronicWeekly = total28 / 4.0;
        Double ratio = (enoughData && chronicWeekly > 0) ? round2(acute / chronicWeekly) : null;

        String risk;
        if (painReports > 0) risk = "HIGH";
        else if (!enoughData) risk = "COLLECTING";
        else if (ratio != null && ratio >= 1.5) risk = "HIGH";
        else if (ratio != null && ratio < 0.8) risk = "LOW";
        else risk = "OK";

        String advice;
        if ("HIGH".equals(risk) && painReports > 0 && ratio != null && ratio >= 1.5) {
            advice = "近 7 天既有疼痛上报、训练量又明显高于平时（负荷比 " + ratio + "），建议本轮明显减载并优先排查疼痛动作；如出现疼痛请暂停该动作，必要时咨询专业人士。";
        } else if ("HIGH".equals(risk) && painReports > 0) {
            advice = "近 7 天有 " + painReports + " 次疼痛上报，建议降低疼痛部位相关动作强度，必要时暂停并咨询专业人士。";
        } else if (!enoughData) {
            advice = "数据积累中（" + dataDays + "/" + DATA_DAYS_NEEDED + " 天），暂不判定负荷高低，继续记录训练后自动评估。";
        } else if ("HIGH".equals(risk)) {
            advice = "近 7 天训练量明显高于过去 4 周平均水平（负荷比 " + ratio + " ≥ 1.5），建议本周安排减载，避免累积疲劳。";
        } else if ("LOW".equals(risk)) {
            advice = "近 7 天训练量低于平时水平（负荷比 " + ratio + "），恢复良好时可逐步回到计划训练量。";
        } else {
            advice = "近 7 天训练量与平时接近，可按当前计划继续渐进。";
        }

        Map<String, Object> suggest = new LinkedHashMap<>();
        suggest.put("intensityDrop", "HIGH".equals(risk) ? 8 : ("LOW".equals(risk) ? 4 : 5));
        suggest.put("setCut", "HIGH".equals(risk) ? 2 : 1);
        suggest.put("note", "HIGH".equals(risk)
                ? "建议加大减载：强度降幅上调、减载周多减 1 组"
                : "按默认减载幅度即可");

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("risk", risk);
        out.put("advice", advice);
        out.put("ratio", ratio);
        out.put("painReports", painReports);
        out.put("acuteVolumeKg", round1(acute));
        out.put("chronicWeeklyVolumeKg", round1(chronicWeekly));
        out.put("sets7", sets7);
        out.put("days7", days7);
        out.put("avgRpe7", sets7 > 0 ? round1(rpe7 / sets7) : null);
        out.put("dataDays", dataDays);
        out.put("dataDaysNeeded", DATA_DAYS_NEEDED);
        out.put("enoughData", enoughData);
        out.put("weeks", weekRows);
        out.put("suggestDeload", suggest);
        return out;
    }

    private static double round1(double v) {
        return BigDecimal.valueOf(v).setScale(1, RoundingMode.HALF_UP).doubleValue();
    }

    private static double round2(double v) {
        return BigDecimal.valueOf(v).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }
}
