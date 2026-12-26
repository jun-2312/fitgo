package com.gs.fitgo.feedback.repository;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gs.fitgo.feedback.domain.TrainingFeedback;
import org.apache.ibatis.annotations.Mapper;

/** M-06 repository：映射 t_training_feedback。 */
@Mapper
public interface TrainingFeedbackMapper extends BaseMapper<TrainingFeedback> {
}
