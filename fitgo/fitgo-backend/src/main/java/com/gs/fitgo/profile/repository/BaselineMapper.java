package com.gs.fitgo.profile.repository;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gs.fitgo.profile.domain.GoalBaseline;
import org.apache.ibatis.annotations.Mapper;

/** M-02 repository：映射 DT-03 t_goal_baseline。 */
@Mapper
public interface BaselineMapper extends BaseMapper<GoalBaseline> {}
