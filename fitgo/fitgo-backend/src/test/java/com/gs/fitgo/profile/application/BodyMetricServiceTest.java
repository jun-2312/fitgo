package com.gs.fitgo.profile.application;

import com.gs.fitgo.common.api.dto.BodyMetricDTO;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.profile.domain.BodyMetric;
import com.gs.fitgo.profile.repository.BodyMetricMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class BodyMetricServiceTest {
    private BodyMetricMapper mapper;
    private BodyMetricService service;

    @BeforeEach
    void setUp() {
        mapper = mock(BodyMetricMapper.class);
        service = new BodyMetricService(mapper);
    }

    private BodyMetricDTO dto(String date, String weight) {
        BodyMetricDTO d = new BodyMetricDTO();
        d.setRecordDate(date);
        if (weight != null) d.setWeightKg(new BigDecimal(weight));
        return d;
    }

    @Test
    void save_new_day_inserts_record() {
        when(mapper.selectOne(any())).thenReturn(null);
        BodyMetricDTO out = service.save(1001L, dto(LocalDate.now().toString(), "72.5"));
        assertEquals("72.5", out.getWeightKg().toPlainString());
        assertEquals(LocalDate.now().toString(), out.getRecordDate());
        assertNotNull(out.getMetricId());
        ArgumentCaptor<BodyMetric> cap = ArgumentCaptor.forClass(BodyMetric.class);
        verify(mapper).insert(cap.capture());
        assertEquals(1001L, cap.getValue().getStudentId());
        verify(mapper, never()).updateById(any(BodyMetric.class));
    }

    @Test
    void save_same_day_updates_existing_instead_of_duplicating() {
        BodyMetric old = new BodyMetric();
        old.setMetricId(99L);
        old.setStudentId(1001L);
        old.setRecordDate(LocalDate.now());
        old.setWeightKg(new BigDecimal("75"));
        when(mapper.selectOne(any())).thenReturn(old);
        BodyMetricDTO out = service.save(1001L, dto(LocalDate.now().toString(), "73.2"));
        assertEquals(99L, out.getMetricId());
        assertEquals("73.2", out.getWeightKg().toPlainString());
        verify(mapper).updateById(any(BodyMetric.class));
        verify(mapper, never()).insert(any(BodyMetric.class));
    }

    @Test
    void save_rejects_empty_payload_and_future_date_and_out_of_range() {
        BodyMetricDTO empty = new BodyMetricDTO();
        empty.setRecordDate(LocalDate.now().toString());
        BizException e1 = assertThrows(BizException.class, () -> service.save(1L, empty));
        assertEquals(ErrorCode.PARAM_INVALID, e1.getErrorCode());

        BizException e2 = assertThrows(BizException.class,
                () -> service.save(1L, dto(LocalDate.now().plusDays(1).toString(), "70")));
        assertEquals(ErrorCode.PARAM_INVALID, e2.getErrorCode());

        BizException e3 = assertThrows(BizException.class,
                () -> service.save(1L, dto(LocalDate.now().toString(), "999")));
        assertEquals(ErrorCode.PARAM_INVALID, e3.getErrorCode());
    }

    @Test
    void remove_only_allows_owner() {
        BodyMetric row = new BodyMetric();
        row.setMetricId(5L);
        row.setStudentId(1L);
        when(mapper.selectById(5L)).thenReturn(row);
        assertThrows(BizException.class, () -> service.remove(2L, 5L));
        verify(mapper, never()).deleteById(anyLong());
        service.remove(1L, 5L);
        verify(mapper).deleteById(5L);
    }
}
