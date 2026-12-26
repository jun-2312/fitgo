package com.gs.fitgo.profile.repository;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gs.fitgo.profile.domain.BodyMetric;
import org.apache.ibatis.annotations.Mapper;

/** M-02 repository：映射 t_body_metric（每张表仅由本模块写入）。 */
@Mapper
public interface BodyMetricMapper extends BaseMapper<BodyMetric> {
}
