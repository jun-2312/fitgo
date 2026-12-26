package com.gs.fitgo.plan.repository;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gs.fitgo.plan.domain.DailySchedule;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.util.List;

/** M-04 repository：映射 DT-08 t_daily_schedule。 */
@Mapper
public interface ScheduleMapper extends BaseMapper<DailySchedule> {
    /** 同一学员当日所有已完成打卡的日课（跨计划版本）。用于一天多次打卡时的计划组数统计。 */
    @Select("""
            SELECT s.schedule_id FROM t_daily_schedule s
            JOIN t_training_plan p ON s.plan_id = p.plan_id
            JOIN t_guidance_relation r ON p.relation_id = r.relation_id
            WHERE r.student_id = #{studentId}
              AND s.train_date = #{trainDate}
              AND s.schedule_status = 'DONE'
            """)
    List<Long> doneScheduleIdsOnDate(@Param("studentId") Long studentId,
                                     @Param("trainDate") LocalDate trainDate);
}
