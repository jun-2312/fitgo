package com.gs.fitgo.checkin.repository;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gs.fitgo.checkin.domain.CheckinSummary;
import org.apache.ibatis.annotations.Mapper;

/** M-05 repository：映射 DT-12 t_checkin_summary。 */
@Mapper
public interface SummaryMapper extends BaseMapper<CheckinSummary> {}
