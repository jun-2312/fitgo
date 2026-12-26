package com.gs.fitgo.plan.repository;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gs.fitgo.plan.domain.PlanExercise;
import org.apache.ibatis.annotations.Mapper;

/** M-04 repository：映射 DT-09 t_plan_exercise。 */
@Mapper
public interface ExerciseMapper extends BaseMapper<PlanExercise> {}
