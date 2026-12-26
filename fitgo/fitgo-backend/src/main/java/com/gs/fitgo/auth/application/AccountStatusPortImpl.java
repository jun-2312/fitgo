package com.gs.fitgo.auth.application;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.gs.fitgo.auth.domain.StudentAccount;
import com.gs.fitgo.auth.repository.AuthMapper;
import com.gs.fitgo.common.port.AccountStatusPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** t_student 唯一写入模块 M-01 的实现：供管理员后台冻结/恢复学员账号。 */
@Service
public class AccountStatusPortImpl implements AccountStatusPort {
    private final AuthMapper students;

    public AccountStatusPortImpl(AuthMapper students) {
        this.students = students;
    }

    @Override
    @Transactional
    public boolean updateStudentStatus(Long studentId, String status) {
        if (studentId == null) return false;
        StudentAccount s = students.selectById(studentId);
        if (s == null) return false;
        s.setAccountStatus(status);
        s.setUpdatedAt(LocalDateTime.now());
        students.updateById(s);
        return true;
    }
}
