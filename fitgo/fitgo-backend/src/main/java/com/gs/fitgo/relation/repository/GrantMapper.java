package com.gs.fitgo.relation.repository;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gs.fitgo.relation.domain.DataGrant;
import org.apache.ibatis.annotations.Mapper;

/** M-03 repository：映射 DT-06 t_data_grant（与关系同事务，IDX-06）。 */
@Mapper
public interface GrantMapper extends BaseMapper<DataGrant> {}
