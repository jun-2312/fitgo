package com.gs.fitgo.review.repository;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gs.fitgo.review.domain.ReportFeedback;
import org.apache.ibatis.annotations.Mapper;

/** M-07 repository：映射 DT-15 t_report_feedback。 */
@Mapper
public interface ReportFeedbackMapper extends BaseMapper<ReportFeedback> {
}
