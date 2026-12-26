package com.gs.fitgo.feedback.repository;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gs.fitgo.feedback.domain.Feedback;
import org.apache.ibatis.annotations.Mapper;

/** M-06 repository：映射 DT-13 t_feedback。 */
@Mapper
public interface FeedbackMapper extends BaseMapper<Feedback> {}
