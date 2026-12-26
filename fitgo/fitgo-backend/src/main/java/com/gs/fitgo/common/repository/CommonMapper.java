package com.gs.fitgo.common.repository;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gs.fitgo.common.domain.AuditLog;
import org.apache.ibatis.annotations.Mapper;

/** M-09 repository：映射 DT-14 t_audit_log，仅本模块 application/横切层可调用（ArchUnit ①③）。 */
@Mapper
public interface CommonMapper extends BaseMapper<AuditLog> {}
