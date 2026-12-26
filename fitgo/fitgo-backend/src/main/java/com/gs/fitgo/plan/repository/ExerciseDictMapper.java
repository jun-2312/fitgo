package com.gs.fitgo.plan.repository;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gs.fitgo.plan.domain.ExerciseDict;
import org.apache.ibatis.annotations.Mapper;

/** M-04 repository：映射附属动作字典表 t_exercise。 */
@Mapper
public interface ExerciseDictMapper extends BaseMapper<ExerciseDict> {}
