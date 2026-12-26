package com.gs.fitgo.profile.application;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.gs.fitgo.common.api.dto.BodyMetricDTO;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.common.util.SnowflakeId;
import com.gs.fitgo.profile.domain.BodyMetric;
import com.gs.fitgo.profile.repository.BodyMetricMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/**
 * 身体数据记录：学员自助记录体重/体脂/围度，同一天按日期覆盖（Upsert）。
 * 只读接口同时供训练档案导出使用（range）。
 */
@Service
public class BodyMetricService {
    private final BodyMetricMapper mapper;

    public BodyMetricService(BodyMetricMapper mapper) { this.mapper = mapper; }

    @Transactional(readOnly = true)
    public List<BodyMetricDTO> list(Long studentId, int days) {
        int n = Math.min(Math.max(days, 1), 730);
        LocalDate from = LocalDate.now().minusDays(n - 1L);
        return range(studentId, from, LocalDate.now());
    }

    @Transactional(readOnly = true)
    public List<BodyMetricDTO> range(Long studentId, LocalDate from, LocalDate to) {
        if (studentId == null || from == null || to == null) return List.of();
        List<BodyMetric> rows = mapper.selectList(Wrappers.<BodyMetric>lambdaQuery()
                .eq(BodyMetric::getStudentId, studentId)
                .ge(BodyMetric::getRecordDate, from)
                .le(BodyMetric::getRecordDate, to)
                .orderByAsc(BodyMetric::getRecordDate));
        List<BodyMetricDTO> out = new ArrayList<>();
        for (BodyMetric m : rows) out.add(view(m));
        return out;
    }

    @Transactional
    public BodyMetricDTO save(Long studentId, BodyMetricDTO dto) {
        if (studentId == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        if (dto == null) throw new BizException(ErrorCode.PARAM_INVALID, "缺少身体数据内容");
        LocalDate date;
        try {
            date = dto.getRecordDate() == null || dto.getRecordDate().isBlank()
                    ? LocalDate.now() : LocalDate.parse(dto.getRecordDate().trim());
        } catch (DateTimeParseException e) {
            throw new BizException(ErrorCode.PARAM_INVALID, "测量日期格式应为 yyyy-MM-dd");
        }
        if (date.isAfter(LocalDate.now())) throw new BizException(ErrorCode.PARAM_INVALID, "测量日期不能晚于今天");
        if (date.isBefore(LocalDate.now().minusYears(3))) throw new BizException(ErrorCode.PARAM_INVALID, "测量日期不能早于三年前");

        BigDecimal weight = range(dto.getWeightKg(), new BigDecimal("20"), new BigDecimal("300"), "体重");
        BigDecimal fat = range(dto.getBodyFatPct(), new BigDecimal("3"), new BigDecimal("60"), "体脂率");
        BigDecimal waist = range(dto.getWaistCm(), new BigDecimal("20"), new BigDecimal("250"), "腰围");
        BigDecimal chest = range(dto.getChestCm(), new BigDecimal("20"), new BigDecimal("250"), "胸围");
        BigDecimal hip = range(dto.getHipCm(), new BigDecimal("20"), new BigDecimal("250"), "臀围");
        BigDecimal arm = range(dto.getArmCm(), new BigDecimal("10"), new BigDecimal("100"), "上臂围");
        BigDecimal thigh = range(dto.getThighCm(), new BigDecimal("10"), new BigDecimal("150"), "大腿围");
        if (weight == null && fat == null && waist == null && chest == null
                && hip == null && arm == null && thigh == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "至少填写体重、体脂率或一项围度");
        }
        String note = dto.getNote() == null ? null : dto.getNote().trim();
        if (note != null && note.length() > 200) throw new BizException(ErrorCode.PARAM_INVALID, "备注最多 200 字");
        if (note != null && note.isEmpty()) note = null;

        BodyMetric row = mapper.selectOne(Wrappers.<BodyMetric>lambdaQuery()
                .eq(BodyMetric::getStudentId, studentId)
                .eq(BodyMetric::getRecordDate, date));
        LocalDateTime now = LocalDateTime.now();
        boolean fresh = row == null;
        if (fresh) {
            row = new BodyMetric();
            row.setMetricId(SnowflakeId.next());
            row.setStudentId(studentId);
            row.setRecordDate(date);
            row.setCreatedAt(now);
        }
        row.setWeightKg(weight);
        row.setBodyFatPct(fat);
        row.setWaistCm(waist);
        row.setChestCm(chest);
        row.setHipCm(hip);
        row.setArmCm(arm);
        row.setThighCm(thigh);
        row.setNote(note);
        row.setUpdatedAt(now);
        if (fresh) mapper.insert(row); else mapper.updateById(row);
        return view(row);
    }

    @Transactional
    public void remove(Long studentId, Long metricId) {
        if (metricId == null) throw new BizException(ErrorCode.PARAM_INVALID, "缺少记录标识");
        BodyMetric row = mapper.selectById(metricId);
        if (row == null) throw new BizException(ErrorCode.PARAM_INVALID, "记录不存在或已删除");
        if (!row.getStudentId().equals(studentId)) throw new BizException(ErrorCode.FORBIDDEN_ROLE);
        mapper.deleteById(metricId);
    }

    private static BigDecimal range(BigDecimal v, BigDecimal min, BigDecimal max, String label) {
        if (v == null) return null;
        if (v.compareTo(min) < 0 || v.compareTo(max) > 0) {
            throw new BizException(ErrorCode.PARAM_INVALID,
                    label + "需在 " + min.stripTrailingZeros().toPlainString() + "-" + max.stripTrailingZeros().toPlainString() + " 之间");
        }
        return v;
    }

    private static BodyMetricDTO view(BodyMetric m) {
        BodyMetricDTO d = new BodyMetricDTO();
        d.setMetricId(m.getMetricId());
        d.setRecordDate(m.getRecordDate() == null ? null : m.getRecordDate().toString());
        d.setWeightKg(m.getWeightKg());
        d.setBodyFatPct(m.getBodyFatPct());
        d.setWaistCm(m.getWaistCm());
        d.setChestCm(m.getChestCm());
        d.setHipCm(m.getHipCm());
        d.setArmCm(m.getArmCm());
        d.setThighCm(m.getThighCm());
        d.setNote(m.getNote());
        return d;
    }
}
