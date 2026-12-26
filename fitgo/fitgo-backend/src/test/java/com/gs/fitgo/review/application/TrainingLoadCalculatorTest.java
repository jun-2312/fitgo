package com.gs.fitgo.review.application;

import com.gs.fitgo.common.api.dto.DailySetStat;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class TrainingLoadCalculatorTest {
    private static DailySetStat stat(LocalDate d, int sets, double volume, double rpeSum) {
        DailySetStat s = new DailySetStat();
        s.setStatDate(d.toString());
        s.setSetsDone(sets);
        s.setVolumeKg(BigDecimal.valueOf(volume));
        s.setRpeSum(BigDecimal.valueOf(rpeSum));
        return s;
    }

    @Test
    void high_ratio_when_acute_volume_far_above_chronic() {
        LocalDate today = LocalDate.now();
        List<DailySetStat> daily = new ArrayList<>();
        // 观察窗第一天的少量记录先把数据积累天数补满 28 天；最近 7 天突然堆量
        daily.add(stat(today.minusDays(27), 2, 200, 14));
        daily.add(stat(today.minusDays(18), 10, 2000, 70));
        daily.add(stat(today.minusDays(11), 10, 2000, 70));
        daily.add(stat(today.minusDays(4), 20, 6000, 140));
        daily.add(stat(today.minusDays(1), 20, 6000, 140));
        Map<String, Object> out = TrainingLoadCalculator.calculate(daily, 0, 8, today);
        assertEquals("HIGH", out.get("risk"));
        assertEquals(true, out.get("enoughData"));
        assertEquals(28, ((Number) out.get("dataDays")).intValue());
        double ratio = ((Number) out.get("ratio")).doubleValue();
        assertTrue(ratio >= 1.5, "ratio=" + ratio);
        assertEquals(8, ((Map<?, ?>) out.get("suggestDeload")).get("intensityDrop"));
        assertEquals(2, ((Map<?, ?>) out.get("suggestDeload")).get("setCut"));
        assertEquals(8, ((List<?>) out.get("weeks")).size());
    }

    @Test
    void pain_report_forces_high_even_with_normal_volume() {
        LocalDate today = LocalDate.now();
        List<DailySetStat> daily = List.of(
                stat(today.minusDays(10), 12, 3000, 84),
                stat(today.minusDays(3), 12, 3000, 84),
                stat(today.minusDays(1), 12, 3000, 84));
        Map<String, Object> out = TrainingLoadCalculator.calculate(daily, 1, 8, today);
        assertEquals("HIGH", out.get("risk"));
        assertTrue(String.valueOf(out.get("advice")).contains("疼痛"));
    }

    @Test
    void low_risk_when_recent_volume_much_lower() {
        LocalDate today = LocalDate.now();
        List<DailySetStat> daily = List.of(
                stat(today.minusDays(27), 20, 6000, 140),
                stat(today.minusDays(20), 20, 6000, 140),
                stat(today.minusDays(15), 20, 6000, 140),
                stat(today.minusDays(9), 20, 6000, 140),
                stat(today.minusDays(2), 5, 800, 35));
        Map<String, Object> out = TrainingLoadCalculator.calculate(daily, 0, 8, today);
        assertEquals("LOW", out.get("risk"));
        assertEquals(4, ((Map<?, ?>) out.get("suggestDeload")).get("intensityDrop"));
    }

    @Test
    void insufficient_data_returns_collecting_instead_of_high_or_low() {
        LocalDate today = LocalDate.now();
        // 仅 11 天数据，近 7 天量很大也不能直接判 HIGH
        List<DailySetStat> daily = List.of(
                stat(today.minusDays(10), 4, 800, 28),
                stat(today.minusDays(3), 20, 6000, 140),
                stat(today.minusDays(1), 20, 6000, 140));
        Map<String, Object> out = TrainingLoadCalculator.calculate(daily, 0, 8, today);
        assertEquals("COLLECTING", out.get("risk"));
        assertNull(out.get("ratio"));
        assertEquals(false, out.get("enoughData"));
        assertEquals(11, ((Number) out.get("dataDays")).intValue());
        assertEquals(28, ((Number) out.get("dataDaysNeeded")).intValue());
        String advice = String.valueOf(out.get("advice"));
        assertTrue(advice.contains("数据积累中（11/28 天）"), advice);
    }

    @Test
    void no_data_returns_collecting_with_zero_ratio() {
        Map<String, Object> out = TrainingLoadCalculator.calculate(List.of(), 0, 8, LocalDate.now());
        assertEquals("COLLECTING", out.get("risk"));
        assertNull(out.get("ratio"));
        assertEquals(0, ((Number) out.get("sets7")).intValue());
        assertEquals(0, ((Number) out.get("dataDays")).intValue());
        assertTrue(String.valueOf(out.get("advice")).contains("数据积累中（0/28 天）"));
    }
}
