package com.gs.fitgo.profile.repository;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gs.fitgo.profile.domain.ProfileRecord;
import org.apache.ibatis.annotations.Mapper;

/** M-02 repository：映射 DT-02 t_profile。 */
@Mapper
public interface ProfileMapper extends BaseMapper<ProfileRecord> {}
