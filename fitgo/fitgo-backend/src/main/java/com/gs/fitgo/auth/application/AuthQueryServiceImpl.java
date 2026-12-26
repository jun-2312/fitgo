package com.gs.fitgo.auth.application;

import com.gs.fitgo.auth.domain.StudentAccount;
import com.gs.fitgo.auth.repository.AuthMapper;
import com.gs.fitgo.common.api.dto.BasicInfoDTO;
import com.gs.fitgo.common.photo.PhotoService;
import com.gs.fitgo.common.util.AesEncryptor;
import com.gs.fitgo.common.util.DesensitizeUtil;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;

@Service
@Transactional(readOnly = true)
public class AuthQueryServiceImpl implements AuthQueryService {
    private final AuthMapper mapper;
    private final AesEncryptor aes;
    private final PhotoService photos;

    public AuthQueryServiceImpl(AuthMapper mapper, AesEncryptor aes, PhotoService photos) {
        this.mapper = mapper;
        this.aes = aes;
        this.photos = photos;
    }

    @Override
    public boolean existsStudent(Long studentId) {
        return studentId != null && mapper.selectById(studentId) != null;
    }

    @Override
    public String maskedPhone(Long studentId) {
        StudentAccount row = studentId == null ? null : mapper.selectById(studentId);
        if (row == null) return "***";
        try {
            return DesensitizeUtil.phone(aes.decrypt(row.getPhone()));
        } catch (Exception e) {
            return "***";
        }
    }

    @Override
    public BasicInfoDTO basicInfo(Long studentId) {
        StudentAccount row = studentId == null ? null : mapper.selectById(studentId);
        if (row == null) return null;
        BasicInfoDTO d = new BasicInfoDTO();
        d.setStudentId(String.valueOf(row.getStudentId()));
        d.setNickname(row.getNickname());
        d.setRealName(row.getRealName());
        d.setGender(row.getGender());
        d.setBirthDate(row.getBirthDate() == null ? null : row.getBirthDate().toString());
        d.setAge(ageOf(row.getBirthDate()));
        String avatarKey = row.getAvatarKey();
        d.setAvatarKey(avatarKey);
        d.setAvatarUrl(avatarKey == null || avatarKey.isBlank() ? "" : photos.issueDownloadUrl(avatarKey));
        return d;
    }

    /** 周岁：按生日是否已过计算，不做「今年减出生年」的粗算。 */
    static Integer ageOf(LocalDate birth) {
        if (birth == null) return null;
        LocalDate now = LocalDate.now();
        if (birth.isAfter(now)) return null;
        int age = now.getYear() - birth.getYear();
        if (now.getDayOfYear() < birth.getDayOfYear()) age--;
        return Math.max(0, age);
    }
}
