package com.gs.fitgo.review.application;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.gs.fitgo.common.port.CoachRatingPort;
import com.gs.fitgo.review.domain.Evaluation;
import com.gs.fitgo.review.repository.EvaluationMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 教练评分聚合（来源 t_evaluation）：学员选教练与管理员端共用同一口径。 */
@Service
@Transactional(readOnly = true)
public class CoachRatingPortImpl implements CoachRatingPort {
    private final EvaluationMapper evaluations;

    public CoachRatingPortImpl(EvaluationMapper evaluations) {
        this.evaluations = evaluations;
    }

    @Override
    public Map<Long, Rating> ratings() {
        Map<Long, Rating> out = new LinkedHashMap<>();
        List<Evaluation> rows = evaluations.selectList(Wrappers.<Evaluation>lambdaQuery());
        Map<Long, double[]> acc = new LinkedHashMap<>();
        for (Evaluation e : rows) {
            if (e.getCoachId() == null || e.getScore() == null) continue;
            double[] a = acc.computeIfAbsent(e.getCoachId(), k -> new double[2]);
            a[0] += e.getScore();
            a[1] += 1;
        }
        for (Map.Entry<Long, double[]> en : acc.entrySet()) {
            double[] a = en.getValue();
            BigDecimal avg = BigDecimal.valueOf(a[0] / a[1]).setScale(1, RoundingMode.HALF_UP);
            out.put(en.getKey(), new Rating(avg, (int) a[1]));
        }
        return out;
    }
}
