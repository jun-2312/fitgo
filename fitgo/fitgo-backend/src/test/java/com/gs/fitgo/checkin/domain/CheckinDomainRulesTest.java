package com.gs.fitgo.checkin.domain;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;

/** FR-13 关键技术点：Epley 1RM 估算与训练容量，口径与批次 5 联调 (60kg×10 → 80.0 / 1640kg) 一致。 */
class CheckinDomainRulesTest {

    @Test
    void Epley公式在reps大于1时生效() {
        assertEquals(new BigDecimal("80.0"),
                CheckinDomainRules.epley1Rm(new BigDecimal("60"), 10));
        assertEquals(new BigDecimal("66.0"),
                CheckinDomainRules.epley1Rm(new BigDecimal("60"), 3));
    }

    @Test
    void reps小于等于1或重量为空时返回原重量() {
        BigDecimal w = new BigDecimal("60");
        assertSame(w, CheckinDomainRules.epley1Rm(w, 1));
        assertSame(w, CheckinDomainRules.epley1Rm(w, 0));
        assertNull(CheckinDomainRules.epley1Rm(null, 10));
    }

    @Test
    void 训练容量等于重量乘次数并保留一位小数() {
        assertEquals(new BigDecimal("600.0"), CheckinDomainRules.volume(new BigDecimal("60"), 10));
        assertEquals(new BigDecimal("1640.0"),
                CheckinDomainRules.volume(new BigDecimal("60"), 10)
                        .add(CheckinDomainRules.volume(new BigDecimal("65"), 8))
                        .add(CheckinDomainRules.volume(new BigDecimal("65"), 8)));
    }
}
