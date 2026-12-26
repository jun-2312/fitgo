package com.gs.fitgo.relation.repository;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gs.fitgo.relation.domain.RelationPause;
import org.apache.ibatis.annotations.Mapper;

/** t_relation_pause（M-03 写入，下游只读通过 RelationQueryService）。 */
@Mapper
public interface RelationPauseMapper extends BaseMapper<RelationPause> {
}
