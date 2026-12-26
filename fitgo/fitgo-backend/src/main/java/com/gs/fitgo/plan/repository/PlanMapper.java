package com.gs.fitgo.plan.repository;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gs.fitgo.plan.domain.TrainingPlan;
import org.apache.ibatis.annotations.Mapper;

/** M-04 repository：映射 DT-07 t_training_plan。 */
@Mapper
public interface PlanMapper extends BaseMapper<TrainingPlan> {}
