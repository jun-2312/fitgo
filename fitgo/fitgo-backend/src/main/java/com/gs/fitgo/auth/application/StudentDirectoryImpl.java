package com.gs.fitgo.auth.application;

import com.gs.fitgo.auth.domain.StudentAccount;
import com.gs.fitgo.auth.repository.AuthMapper;
import com.gs.fitgo.common.photo.PhotoService;
import com.gs.fitgo.common.port.StudentDirectory;
import com.gs.fitgo.common.util.AesEncryptor;
import com.gs.fitgo.common.util.DesensitizeUtil;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** M-01 实现 M-09 学员展示目录端口：只暴露昵称与脱敏手机号，不泄露手机号明文。 */
@Service
public class StudentDirectoryImpl implements StudentDirectory {
    private final AuthMapper mapper;
    private final AesEncryptor aes;
    private final PhotoService photos;

    public StudentDirectoryImpl(AuthMapper mapper, AesEncryptor aes, PhotoService photos) {
        this.mapper = mapper;
        this.aes = aes;
        this.photos = photos;
    }

    @Override
    @Transactional(readOnly = true)
    public String displayName(Long studentId) {
        if (studentId == null) return null;
        StudentAccount s = mapper.selectById(studentId);
        if (s == null) return null;
        String name = s.getNickname();
        if (name == null || name.isBlank()) name = s.getRealName();
        return name == null || name.isBlank() ? null : name.trim();
    }

    @Override
    @Transactional(readOnly = true)
    public String maskedPhone(Long studentId) {
        if (studentId == null) return null;
        StudentAccount s = mapper.selectById(studentId);
        if (s == null || s.getPhone() == null || s.getPhone().isBlank()) return null;
        try {
            return DesensitizeUtil.phone(aes.decrypt(s.getPhone()));
        } catch (Exception e) {
            // 桩手机号（非 AES 密文）不解密失败即视为无实体号，前端显示「未绑定」
            return null;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public String avatarUrl(Long studentId) {
        if (studentId == null) return "";
        StudentAccount s = mapper.selectById(studentId);
        if (s == null || s.getAvatarKey() == null || s.getAvatarKey().isBlank()) return "";
        return photos.issueDownloadUrl(s.getAvatarKey());
    }
}
