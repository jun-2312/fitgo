package com.gs.fitgo.admin.application;

import com.gs.fitgo.admin.repository.AdminDashboardMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 运营看板实现：跨表只读聚合 + 近 7 日补齐零值日期，保证前端柱状图不会缺天。 */
@Service
@Transactional(readOnly = true)
public class AdminDashboardServiceImpl implements AdminDashboardService {

    /** 趋势窗口天数与完课率统计窗口（28 天 = 4 个自然周）。 */
    static final int TREND_DAYS = 7;
    static final int RATE_DAYS = 28;

    private final AdminDashboardMapper mapper;
    private final AdminQueryService adminQuery;

    public AdminDashboardServiceImpl(AdminDashboardMapper mapper, AdminQueryService adminQuery) {
        this.mapper = mapper;
        this.adminQuery = adminQuery;
    }

    @Override
    public Map<String, Object> dashboard() {
        LocalDate today = LocalDate.now();
        LocalDate trendFrom = today.minusDays(TREND_DAYS - 1L);
        LocalDate rateFrom = today.minusDays(RATE_DAYS - 1L);

        Map<String, Object> out = new LinkedHashMap<>();

        // 1) 规模：学员 + 教练（复用资质审核页的同一份 overview 口径，数字不会两页对不上）
        Map<String, Object> stu = mapper.studentStats();
        out.put("studentTotal", num(stu, "total"));
        out.put("studentNormal", num(stu, "normal"));
        out.put("coaches", adminQuery.overview());

        // 2) 关系状态分布：服务中（RS_04/RS_06）算活跃，RS_02 算待处理
        Map<String, Long> relBy = groupCount(mapper.relationStatusCounts(), "status");
        Map<String, Object> relations = new LinkedHashMap<>();
        long active = relBy.getOrDefault("RS_04", 0L) + relBy.getOrDefault("RS_06", 0L);
        long pending = relBy.getOrDefault("RS_02", 0L);
        long ended = relBy.getOrDefault("RS_07", 0L);
        long total = relBy.values().stream().mapToLong(Long::longValue).sum();
        relations.put("active", active);
        relations.put("pending", pending);
        relations.put("ended", ended);
        relations.put("total", total);
        out.put("relations", relations);

        // 3) 调休：待审批是运营要盯的积压项
        Map<String, Long> adjBy = groupCount(mapper.adjustStatusCounts(), "status");
        Map<String, Object> adjusts = new LinkedHashMap<>();
        adjusts.put("pending", adjBy.getOrDefault("PENDING", 0L));
        adjusts.put("approved", adjBy.getOrDefault("APPROVED", 0L));
        adjusts.put("rejected", adjBy.getOrDefault("REJECTED", 0L));
        adjusts.put("cancelled", adjBy.getOrDefault("CANCELLED", 0L));
        adjusts.put("total", adjBy.values().stream().mapToLong(Long::longValue).sum());
        out.put("adjusts", adjusts);

        // 4) 近 28 天完课率：分母只取「应练日期 ≤ 今天」的应练组（来自已派发计划，未打卡的应练日也计入，
        //    未来日期、暂停期与补录日课不计）；分子取同一窗口内的实练组数。分母为空时完课率为 null（前端显示 —）。
        long planned = num(mapper.windowPlannedSets(rateFrom, today), "plannedSets");
        long done = num(mapper.windowDoneSets(rateFrom, today), "doneSets");
        Map<String, Object> window = new LinkedHashMap<>();
        window.put("from", rateFrom.toString());
        window.put("to", today.toString());
        window.put("plannedSets", planned);
        window.put("doneSets", done);
        window.put("completionRate", planned <= 0 ? null : BigDecimal.valueOf(done * 100.0 / planned).setScale(1, RoundingMode.HALF_UP));
        out.put("window", window);

        out.put("trend", trend(trendFrom, today));

        out.put("coachLoad", mapper.coachLoad());
        return out;
    }

    /** 近 7 日趋势：先按天建骨架，再填数据，缺的日期补 0，天数固定为 7。 */
    private List<Map<String, Object>> trend(LocalDate from, LocalDate today) {
        Map<String, Map<String, Object>> byDate = new LinkedHashMap<>();
        List<Map<String, Object>> doneRows = mapper.dailyTrend(from, today);
        if (doneRows != null) {
            for (Map<String, Object> row : doneRows) {
                if (row == null) continue;
                String d = str(row, "statDate");
                if (d != null) byDate.put(d, row);
            }
        }
        // 计划组数改由「应练组」口径覆盖：某天只有计划没打卡时，趋势里也应看到应练组数
        Map<String, Map<String, Object>> plannedByDate = new LinkedHashMap<>();
        List<Map<String, Object>> plannedRows = mapper.dailyPlanned(from, today);
        if (plannedRows != null) {
            for (Map<String, Object> row : plannedRows) {
                if (row == null) continue;
                String d = str(row, "statDate");
                if (d != null) plannedByDate.put(d, row);
            }
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (LocalDate d = from; !d.isAfter(today); d = d.plusDays(1)) {
            String key = d.toString();
            Map<String, Object> row = byDate.get(key);
            Map<String, Object> plannedRow = plannedByDate.get(key);
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("statDate", key);
            item.put("plannedSets", plannedRow != null ? num(plannedRow, "plannedSets") : num(row, "plannedSets"));
            item.put("doneSets", num(row, "doneSets"));
            item.put("activeStudents", num(row, "activeStudents"));
            out.add(item);
        }
        return out;
    }

    private static Map<String, Long> groupCount(List<Map<String, Object>> rows, String key) {
        Map<String, Long> out = new LinkedHashMap<>();
        if (rows == null) return out;
        for (Map<String, Object> r : rows) {
            if (r == null) continue;
            String k = str(r, key);
            if (k != null) out.put(k, num(r, "cnt"));
        }
        return out;
    }

    private static String str(Map<String, Object> row, String key) {
        if (row == null) return null;
        Object v = row.get(key);
        return v == null ? null : String.valueOf(v);
    }

    /** 汇总值统一转 long：MySQL 的 COUNT 是 BIGINT，SUM 常返回 DECIMAL，空表时可能为 null。 */
    private static long num(Map<String, Object> row, String key) {
        if (row == null) return 0L;
        Object v = row.get(key);
        if (v instanceof Number n) return n.longValue();
        if (v == null) return 0L;
        try { return new BigDecimal(v.toString()).longValue(); } catch (NumberFormatException e) { return 0L; }
    }
}
