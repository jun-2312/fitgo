package com.gs.fitgo.checkin.repository;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gs.fitgo.checkin.domain.TrainingSession;
import org.apache.ibatis.annotations.Mapper;

/** M-05 repository：映射 DT-10 t_training_session。 */
@Mapper
public interface SessionMapper extends BaseMapper<TrainingSession> {}
