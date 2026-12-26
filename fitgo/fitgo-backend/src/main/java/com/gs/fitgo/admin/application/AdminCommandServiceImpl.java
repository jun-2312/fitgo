package com.gs.fitgo.admin.application;

import com.gs.fitgo.admin.domain.CoachAccount;
import com.gs.fitgo.admin.repository.AdminDashboardMapper;
import com.gs.fitgo.admin.repository.AdminMapper;
import com.gs.fitgo.common.audit.AuditLogger;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.common.notify.NotifyService;
import com.gs.fitgo.common.port.AccountStatusPort;
import com.gs.fitgo.common.port.CoachServiceStatusPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Set;

@Service
public class AdminCommandServiceImpl implements AdminCommandService {
    private static final Set<String> STATUSES = Set.of("AVAILABLE", "UNAVAILABLE", "DISABLED");
    private static final Set<String> CERT = Set.of("PENDING", "PASSED", "REJECTED", "EXPIRED");
    private static final Set<String> CERT_INVALID = Set.of("REJECTED", "EXPIRED");

    private static final Set<String> STUDENT_STATUSES = Set.of("NORMAL", "FROZEN", "CANCELLED");

    private final AdminMapper mapper;
    private final AdminDashboardMapper dashboard;
    private final AuditLogger audit;
    private final CoachServiceStatusPort coachStatus;
    private final AccountStatusPort accounts;
    private final NotifyService notify;

    public AdminCommandServiceImpl(AdminMapper mapper, AdminDashboardMapper dashboard, AuditLogger audit,
                                   CoachServiceStatusPort coachStatus, AccountStatusPort accounts,
                                   NotifyService notify) {
        this.mapper = mapper;
        this.dashboard = dashboard;
        this.audit = audit;
        this.coachStatus = coachStatus;
        this.accounts = accounts;
        this.notify = notify;
    }

    @Override
    @Transactional
    public void updateServiceStatus(Long coachId, String status) {
        if (coachId == null || !STATUSES.contains(status)) throw new BizException(ErrorCode.PARAM_INVALID);
        CoachAccount c = mapper.selectById(coachId);
        if (c == null) throw new BizException(ErrorCode.PARAM_INVALID, "教练不存在");
        String before = c.getServiceStatus();
        c.setServiceStatus(status);
        c.setUpdatedAt(LocalDateTime.now());
        mapper.updateById(c);

        // C3 联动：停用要让存量指导关系停止服务；恢复只解冻此前被管理员冻结的关系。
        Long op = operatorId();
        if ("DISABLED".equals(status) && !"DISABLED".equals(before)) {
            coachStatus.suspendService(coachId, "管理员停用服务", op);
        } else if ("AVAILABLE".equals(status) && "DISABLED".equals(before)) {
            coachStatus.resumeService(coachId, op);
        }
        // 停用/恢复服务属于影响学员的运营动作，必须留痕
        audit.log(op, "ADMIN", "STATUS_CHANGE", "COACH", coachId, before, status);
    }

    @Override
    @Transactional
    public void review(Long coachId, String certStatus, Long operatorId) {
        if (coachId == null || !CERT.contains(certStatus))
            throw new BizException(ErrorCode.PARAM_INVALID, "资质状态只能是 PENDING/PASSED/REJECTED/EXPIRED");
        CoachAccount c = mapper.selectById(coachId);
        if (c == null) throw new BizException(ErrorCode.PARAM_INVALID, "教练不存在");
        String beforeCert = c.getCertStatus();
        String beforeService = c.getServiceStatus();
        c.setCertStatus(certStatus);

        // 资质失效等同停用：学员端目录和登录都会拦住，存量关系也必须同步暂停。
        if (CERT_INVALID.contains(certStatus)) {
            c.setServiceStatus("DISABLED");
        } else if ("PASSED".equals(certStatus) && "UNAVAILABLE".equals(beforeService)) {
            // 新入驻教练资质通过后自动开通服务：否则停在 UNAVAILABLE 会导致「审核通过仍登不进来」。
            // 仅联动 UNAVAILABLE；已被停用的 DISABLED 保持不变，须由管理员显式恢复。
            c.setServiceStatus("AVAILABLE");
        }
        c.setUpdatedAt(LocalDateTime.now());
        mapper.updateById(c);

        Long op = operatorId == null ? 0L : operatorId;
        if (CERT_INVALID.contains(certStatus) && !certStatus.equals(beforeCert)) {
            coachStatus.suspendService(coachId, "资质审核为 " + certStatus, op);
        } else if ("PASSED".equals(certStatus) && "AVAILABLE".equals(c.getServiceStatus())
                && !"AVAILABLE".equals(beforeService)) {
            coachStatus.resumeService(coachId, op);
        }
        if (!java.util.Objects.equals(beforeService, c.getServiceStatus())) {
            audit.log(op, "ADMIN", "STATUS_CHANGE", "COACH_SERVICE", coachId,
                    beforeService, c.getServiceStatus());
        }
        audit.log(op, "ADMIN", "STATUS_CHANGE", "COACH_CERT", coachId, beforeCert, certStatus);
    }

    @Override
    @Transactional
    public void updateStudentStatus(Long studentId, String accountStatus, Long operatorId) {
        if (studentId == null || accountStatus == null || !STUDENT_STATUSES.contains(accountStatus)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "账号状态只能是 NORMAL / FROZEN / CANCELLED");
        }
        // t_student 归 M-01 写入：通过端口更新，管理员模块不直连对方 Mapper
        String before = dashboard.studentAccountStatus(studentId);
        if (before == null) throw new BizException(ErrorCode.PARAM_INVALID, "学员不存在");
        if (before.equals(accountStatus)) return;
        if (!accounts.updateStudentStatus(studentId, accountStatus)) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "更新学员状态失败");
        }
        Long op = operatorId == null ? operatorId() : operatorId;
        audit.log(op, "ADMIN", "STATUS_CHANGE", "STUDENT", studentId, before, accountStatus);
        if ("FROZEN".equals(accountStatus)) {
            notify.pushTo(studentId, "ACCOUNT", "账号已被管理员冻结，如有疑问请联系管理员");
        }
    }

    @Override
    @Transactional
    public int announce(String content, Long operatorId) {
        if (content == null || content.isBlank()) throw new BizException(ErrorCode.PARAM_INVALID, "公告内容不能为空");
        String text = content.trim();
        if (text.length() > 500) throw new BizException(ErrorCode.PARAM_INVALID, "公告最多 500 字");
        int n = 0;
        for (Long uid : dashboard.broadcastUserIds()) {
            if (uid == null) continue;
            notify.pushTo(uid, "ANNOUNCEMENT", text);
            n++;
        }
        Long op = operatorId == null ? operatorId() : operatorId;
        audit.log(op, "ADMIN", "ANNOUNCE", "NOTIFICATION", 0L, null, "push " + n + " users");
        return n;
    }

    /** 服务状态变更的审计操作人：由安全上下文提供，缺省记为 0（系统）。 */
    private static Long operatorId() {
        var u = com.gs.fitgo.common.security.CurrentUserHolder.get();
        return u == null || u.getUserId() == null ? 0L : u.getUserId();
    }
}
