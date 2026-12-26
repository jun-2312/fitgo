package com.gs.fitgo.admin.repository;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gs.fitgo.admin.domain.CoachAccount;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/** M-08 repository：映射 DT-04 t_coach；容量占用用参数化条件 UPDATE 保证并发安全。 */
@Mapper
public interface AdminMapper extends BaseMapper<CoachAccount> {

    @Update("UPDATE t_coach SET active_student_cnt = active_student_cnt + 1 "
            + "WHERE coach_id = #{coachId} AND active_student_cnt < #{capacity}")
    int reserveCapacity(@Param("coachId") Long coachId, @Param("capacity") int capacity);

    @Update("UPDATE t_coach SET active_student_cnt = GREATEST(active_student_cnt - 1, 0) "
            + "WHERE coach_id = #{coachId}")
    int releaseCapacity(@Param("coachId") Long coachId);
}
