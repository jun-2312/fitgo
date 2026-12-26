package com.gs.fitgo.common.port;

import java.math.BigDecimal;
import java.util.Map;

/** 跨模块只读端口：教练评分聚合（学员评价按 1-5 分，平均分保留 1 位小数）。 */
public interface CoachRatingPort {
    Map<Long, Rating> ratings();

    /** 某教练的评分与评价条数。 */
    record Rating(BigDecimal avg, int count) {}
}
