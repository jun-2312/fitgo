package com.gs.fitgo.admin.application;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.gs.fitgo.admin.domain.CoachAccount;
import com.gs.fitgo.admin.repository.AdminDashboardMapper;
import com.gs.fitgo.admin.repository.AdminMapper;
import com.gs.fitgo.common.api.PageResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
public class AdminQueryServiceImpl implements AdminQueryService {
    private final AdminMapper mapper;
    private final AdminDashboardMapper dashboard;

    public AdminQueryServiceImpl(AdminMapper mapper, AdminDashboardMapper dashboard) {
        this.mapper = mapper;
        this.dashboard = dashboard;
    }

    @Override
    public Map<String, Object> overview() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalCoaches", mapper.selectCount(null));
        out.put("pendingCoaches", mapper.selectCount(Wrappers.<CoachAccount>lambdaQuery()
                .eq(CoachAccount::getCertStatus, "PENDING")));
        out.put("passedCoaches", mapper.selectCount(Wrappers.<CoachAccount>lambdaQuery()
                .eq(CoachAccount::getCertStatus, "PASSED")));
        out.put("availableCoaches", mapper.selectCount(Wrappers.<CoachAccount>lambdaQuery()
                .eq(CoachAccount::getServiceStatus, "AVAILABLE")));
        return out;
    }

    @Override
    public List<Map<String, Object>> coaches(String certStatus) {
        List<CoachAccount> rows = mapper.selectList(Wrappers.<CoachAccount>lambdaQuery()
                .eq(certStatus != null && !certStatus.isBlank(), CoachAccount::getCertStatus, certStatus)
                .orderByAsc(CoachAccount::getCertStatus)
                .orderByAsc(CoachAccount::getCoachId));
        List<Map<String, Object>> out = new ArrayList<>();
        for (CoachAccount c : rows) out.add(coachRow(c));
        return out;
    }

    @Override
    public PageResult<Map<String, Object>> coachesPage(String certStatus, int page, int size) {
        int p = Math.max(page, 1);
        int s = Math.min(Math.max(size, 1), 100);
        boolean filtered = certStatus != null && !certStatus.isBlank();
        Long total = mapper.selectCount(Wrappers.<CoachAccount>lambdaQuery()
                .eq(filtered, CoachAccount::getCertStatus, certStatus));
        long count = total == null ? 0 : total;
        List<Map<String, Object>> out = new ArrayList<>();
        if (count > 0) {
            List<CoachAccount> rows = mapper.selectList(Wrappers.<CoachAccount>lambdaQuery()
                    .eq(filtered, CoachAccount::getCertStatus, certStatus)
                    .orderByAsc(CoachAccount::getCertStatus)
                    .orderByAsc(CoachAccount::getCoachId)
                    .last("LIMIT " + s + " OFFSET " + (long) (p - 1) * s));
            for (CoachAccount c : rows) out.add(coachRow(c));
        }
        return PageResult.of(out, count, p, s);
    }

    private static Map<String, Object> coachRow(CoachAccount c) {
        // 只给元数据：手机号不返回，年代/学员数用于判断服务容量
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("coachId", c.getCoachId());
        m.put("displayName", c.getDisplayName());
        m.put("certNo", c.getCertNo());
        m.put("certStatus", c.getCertStatus());
        m.put("serviceStatus", c.getServiceStatus());
        m.put("specialty", c.getSpecialty());
        m.put("yearsOfExp", c.getYearsOfExp());
        m.put("activeStudentCnt", c.getActiveStudentCnt());
        m.put("intro", c.getIntro());
        m.put("updatedAt", c.getUpdatedAt() == null ? "" : c.getUpdatedAt().toString());
        return m;
    }

    @Override
    public List<Map<String, Object>> students(String keyword) {
        String kw = keyword == null ? "" : keyword.trim();
        return dashboard.studentsPage(kw, 100, 0L);
    }

    @Override
    public List<Map<String, Object>> feedback(int limit) {
        return dashboard.feedbackPage(Math.min(Math.max(limit, 1), 200), 0L);
    }

    @Override
    public List<Map<String, Object>> evaluations(int limit) {
        return dashboard.evaluationsPage(Math.min(Math.max(limit, 1), 200), 0L);
    }

    @Override
    public PageResult<Map<String, Object>> studentsPage(String keyword, int page, int size) {
        int p = Math.max(page, 1);
        int s = Math.min(Math.max(size, 1), 100);
        String kw = keyword == null ? "" : keyword.trim();
        long total = dashboard.countStudents(kw);
        List<Map<String, Object>> list = total == 0 ? List.of()
                : dashboard.studentsPage(kw, s, (long) (p - 1) * s);
        return PageResult.of(list, total, p, s);
    }

    @Override
    public PageResult<Map<String, Object>> feedbackPage(int page, int size) {
        int p = Math.max(page, 1);
        int s = Math.min(Math.max(size, 1), 100);
        long total = dashboard.countFeedback();
        List<Map<String, Object>> list = total == 0 ? List.of()
                : dashboard.feedbackPage(s, (long) (p - 1) * s);
        return PageResult.of(list, total, p, s);
    }

    @Override
    public PageResult<Map<String, Object>> evaluationsPage(int page, int size) {
        int p = Math.max(page, 1);
        int s = Math.min(Math.max(size, 1), 100);
        long total = dashboard.countEvaluations();
        List<Map<String, Object>> list = total == 0 ? List.of()
                : dashboard.evaluationsPage(s, (long) (p - 1) * s);
        return PageResult.of(list, total, p, s);
    }

    @Override
    public List<Map<String, Object>> coachRatings() {
        return dashboard.coachRatings();
    }
}
