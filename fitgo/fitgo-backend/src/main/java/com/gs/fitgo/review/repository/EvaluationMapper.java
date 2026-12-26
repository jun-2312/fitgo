package com.gs.fitgo.review.repository;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gs.fitgo.review.domain.Evaluation;
import org.apache.ibatis.annotations.Mapper;

/** M-07 repository：映射 t_evaluation。 */
@Mapper
public interface EvaluationMapper extends BaseMapper<Evaluation> {}
