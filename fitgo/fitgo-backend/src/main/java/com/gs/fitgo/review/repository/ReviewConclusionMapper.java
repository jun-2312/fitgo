package com.gs.fitgo.review.repository;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gs.fitgo.review.domain.ReviewConclusion;
import org.apache.ibatis.annotations.Mapper;

/** M-07 repository：映射 t_review_conclusion。 */
@Mapper
public interface ReviewConclusionMapper extends BaseMapper<ReviewConclusion> {}
