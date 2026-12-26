package com.gs.fitgo.auth.repository;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gs.fitgo.auth.domain.StudentAccount;
import org.apache.ibatis.annotations.Mapper;

/** M-01 repository：映射 DT-01 t_student，仅本模块 application 层可调用（ArchUnit ①③）。 */
@Mapper
public interface AuthMapper extends BaseMapper<StudentAccount> {}
