package com.gs.fitgo.relation.repository;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gs.fitgo.relation.domain.GuidanceRelation;
import org.apache.ibatis.annotations.Mapper;

/** M-03 repository：映射 DT-05 t_guidance_relation，仅本模块 application 层可调用。 */
@Mapper
public interface RelationMapper extends BaseMapper<GuidanceRelation> {}
