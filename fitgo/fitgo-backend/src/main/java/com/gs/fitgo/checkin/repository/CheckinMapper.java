package com.gs.fitgo.checkin.repository;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gs.fitgo.checkin.domain.SetRecord;
import com.gs.fitgo.common.api.dto.DailySetStat;
import com.gs.fitgo.common.api.dto.ExerciseCurvePoint;
import com.gs.fitgo.common.api.dto.ExerciseProgressPoint;
import com.gs.fitgo.common.api.dto.LastPerformanceSetRow;
import com.gs.fitgo.common.api.dto.MuscleSetStat;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** M-05 repository：映射 DT-11 t_set_record。 */
@Mapper
public interface CheckinMapper extends BaseMapper<SetRecord> {

    /**
     * 按肌群汇总观察窗内的有效组（RPE ≥ 6）。
     * 动作归属走 plan_exercise_id；旧记录该字段为空时落进空肌群，由 M-07 单列，不猜部位。
     */
    @Select("""
            SELECT COALESCE(e.muscle_group, '')        AS muscle,
                   COUNT(*)                           AS setsDone,
                   COALESCE(SUM(r.weight_kg * r.reps), 0) AS volumeKg,
                   COALESCE(AVG(r.rpe), 0)            AS avgRpe,
                   COUNT(DISTINCT DATE(r.occurred_at)) AS trainDays
            FROM t_set_record r
            LEFT JOIN t_plan_exercise e ON e.item_id = r.plan_exercise_id
            WHERE r.student_id = #{studentId}
              AND r.occurred_at >= #{from} AND r.occurred_at < #{to}
              AND r.rpe >= 6
            GROUP BY COALESCE(e.muscle_group, '')
            """)
    List<MuscleSetStat> muscleStats(@Param("studentId") Long studentId,
                                    @Param("from") LocalDateTime from,
                                    @Param("to") LocalDateTime to);

    /** 按天汇总观察窗内的组数/容量/RPE 合计，供出勤格与总体指标使用。 */
    @Select("""
            SELECT DATE_FORMAT(r.occurred_at, '%Y-%m-%d')  AS statDate,
                   COUNT(*)                                AS setsDone,
                   COALESCE(SUM(r.weight_kg * r.reps), 0)  AS volumeKg,
                   COALESCE(SUM(r.rpe), 0)                 AS rpeSum
            FROM t_set_record r
            WHERE r.student_id = #{studentId}
              AND r.occurred_at >= #{from} AND r.occurred_at < #{to}
              AND r.rpe >= 6
            GROUP BY DATE_FORMAT(r.occurred_at, '%Y-%m-%d')
            ORDER BY DATE_FORMAT(r.occurred_at, '%Y-%m-%d')
            """)
    List<DailySetStat> dailyStats(@Param("studentId") Long studentId,
                                  @Param("from") LocalDateTime from,
                                  @Param("to") LocalDateTime to);

    /** 某一天该学员有效组数与容量（RPE ≥ 6，与 muscleStats/dailyStats/阶段报告同口径，汇总一天多次会话）。 */
    @Select("""
            SELECT COUNT(*) AS doneSets,
                   COALESCE(SUM(r.weight_kg * r.reps), 0) AS volumeKg
            FROM t_set_record r
            WHERE r.student_id = #{studentId}
              AND r.occurred_at >= #{from} AND r.occurred_at < #{to}
              AND r.rpe >= 6
            """)
    Map<String, Object> dayAggregate(@Param("studentId") Long studentId,
                                     @Param("from") LocalDateTime from,
                                     @Param("to") LocalDateTime to);

    /** 最近一次有效打卡日期（yyyy-MM-dd）；无记录返回 null。低敏信息，不含重量次数。 */
    @Select("""
            SELECT DATE_FORMAT(MAX(r.occurred_at), '%Y-%m-%d')
            FROM t_set_record r
            WHERE r.student_id = #{studentId} AND r.rpe >= 6
            """)
    String lastCheckinDate(@Param("studentId") Long studentId);

    /**
     * 按「日期 + 动作」汇总进步曲线数据（有效组 RPE ≥ 6）：当天该动作最大重量、总容量、组数、最高次数。
     * 动作名来自动作明细 t_plan_exercise；早期没有 plan_exercise_id 的记录不参与（无法归属动作，不猜）。
     */
    @Select("""
            SELECT DATE_FORMAT(r.occurred_at, '%Y-%m-%d') AS statDate,
                   e.exercise_name                        AS exerciseName,
                   MAX(r.weight_kg)                       AS maxWeightKg,
                   COALESCE(SUM(r.weight_kg * r.reps), 0) AS volumeKg,
                   COUNT(*)                               AS setsDone,
                   MAX(r.reps)                            AS topReps
            FROM t_set_record r
            JOIN t_plan_exercise e ON e.item_id = r.plan_exercise_id
            WHERE r.student_id = #{studentId}
              AND r.occurred_at >= #{from}
              AND e.exercise_name IS NOT NULL AND e.exercise_name <> ''
              AND r.rpe >= 6
            GROUP BY DATE_FORMAT(r.occurred_at, '%Y-%m-%d'), e.exercise_name
            ORDER BY DATE_FORMAT(r.occurred_at, '%Y-%m-%d'), e.exercise_name
            """)
    List<ExerciseProgressPoint> exerciseProgress(@Param("studentId") Long studentId,
                                                 @Param("from") LocalDateTime from);

    /**
     * 成绩进步曲线：按「日期 + 动作」取当天最佳估算 1RM 的一组（Epley，reps 1~repCap 且 RPE ≥ 6）。
     * 同日同动作多组以 e1RM 最大者为准；并列时取重量更高、次数更高、record_id 更大者。
     * 动作名来自动作明细 t_plan_exercise；没有动作归属的记录不参与（不猜动作）。
     */
    @Select("""
            SELECT t.statDate   AS statDate,
                   t.exerciseName AS exerciseName,
                   t.e1rmKg     AS e1rmKg,
                   t.weightKg   AS weightKg,
                   t.reps       AS reps
            FROM (
                SELECT DATE_FORMAT(r.occurred_at, '%Y-%m-%d') AS statDate,
                       e.exercise_name                       AS exerciseName,
                       CASE WHEN r.reps <= 1 THEN r.weight_kg
                            ELSE ROUND(r.weight_kg * (1 + r.reps / 30), 1) END AS e1rmKg,
                       r.weight_kg                           AS weightKg,
                       r.reps                                AS reps,
                       ROW_NUMBER() OVER (
                           PARTITION BY DATE(r.occurred_at), e.exercise_name
                           ORDER BY (CASE WHEN r.reps <= 1 THEN r.weight_kg
                                          ELSE r.weight_kg * (1 + r.reps / 30) END) DESC,
                                    r.weight_kg DESC, r.reps DESC, r.record_id DESC
                       ) AS rn
                FROM t_set_record r
                JOIN t_plan_exercise e ON e.item_id = r.plan_exercise_id
                WHERE r.student_id = #{studentId}
                  AND r.occurred_at >= #{from}
                  AND e.exercise_name IS NOT NULL AND e.exercise_name <> ''
                  AND r.weight_kg IS NOT NULL AND r.weight_kg > 0
                  AND r.reps >= 1 AND r.reps <= #{repCap}
                  AND r.rpe >= 6
            ) t
            WHERE t.rn = 1
            ORDER BY t.statDate, t.exerciseName
            """)
    List<ExerciseCurvePoint> exerciseCurvePoints(@Param("studentId") Long studentId,
                                                 @Param("from") LocalDateTime from,
                                                 @Param("repCap") int repCap);

    /**
     * 自重动作进步曲线：weight_kg = 0（引体向上、平板支撑、卷腹等自重动作）且 RPE ≥ 6，
     * 按「日期 + 动作」取当日最高有效次数（不套用 Epley，自重以次数/时长进步衡量）。
     */
    @Select("""
            SELECT t.statDate     AS statDate,
                   t.exerciseName AS exerciseName,
                   t.metricValue  AS metricValue,
                   t.reps         AS reps
            FROM (
                SELECT DATE_FORMAT(r.occurred_at, '%Y-%m-%d') AS statDate,
                       e.exercise_name                       AS exerciseName,
                       CAST(MAX(r.reps) AS DECIMAL(10, 1))   AS metricValue,
                       MAX(r.reps)                           AS reps,
                       ROW_NUMBER() OVER (
                           PARTITION BY DATE(r.occurred_at), e.exercise_name
                           ORDER BY MAX(r.reps) DESC, MAX(r.rpe) DESC
                       ) AS rn
                FROM t_set_record r
                JOIN t_plan_exercise e ON e.item_id = r.plan_exercise_id
                WHERE r.student_id = #{studentId}
                  AND r.occurred_at >= #{from}
                  AND e.exercise_name IS NOT NULL AND e.exercise_name <> ''
                  AND (r.weight_kg IS NULL OR r.weight_kg = 0)
                  AND r.reps >= 1
                  AND r.rpe >= 6
                GROUP BY DATE(r.occurred_at), e.exercise_name
            ) t
            WHERE t.rn = 1
            ORDER BY t.statDate, t.exerciseName
            """)
    List<ExerciseCurvePoint> bodyweightCurvePoints(@Param("studentId") Long studentId,
                                                   @Param("from") LocalDateTime from);

    /**
     * 上次成绩：每个动作最近一个训练日（早于 before，即今天 0 点）的逐组重量 × 次数。
     * 只取最近一天，按组号排列；同动作同组多次提交取最新一条（更新覆盖）。
     */
    @Select("""
            <script>
            SELECT t.exerciseName AS exerciseName,
                   t.statDate     AS statDate,
                   t.setNo        AS setNo,
                   t.weightKg     AS weightKg,
                   t.reps         AS reps
            FROM (
                SELECT e.exercise_name                     AS exerciseName,
                       DATE_FORMAT(r.occurred_at, '%Y-%m-%d') AS statDate,
                       r.set_no                            AS setNo,
                       r.weight_kg                         AS weightKg,
                       r.reps                              AS reps,
                       ROW_NUMBER() OVER (
                           PARTITION BY e.exercise_name, r.set_no
                           ORDER BY r.occurred_at DESC, r.record_id DESC
                       ) AS rn_set,
                       DENSE_RANK() OVER (
                           PARTITION BY e.exercise_name
                           ORDER BY DATE(r.occurred_at) DESC
                       ) AS rnk_day
                FROM t_set_record r
                JOIN t_plan_exercise e ON e.item_id = r.plan_exercise_id
                WHERE r.student_id = #{studentId}
                  AND r.occurred_at &lt; #{before}
                  AND e.exercise_name IN
                  <foreach collection="names" item="n" open="(" separator="," close=")">#{n}</foreach>
                  AND r.weight_kg IS NOT NULL AND r.weight_kg &gt;= 0
            ) t
            WHERE t.rnk_day = 1 AND t.rn_set = 1
            ORDER BY t.exerciseName, t.setNo
            </script>
            """)
    List<LastPerformanceSetRow> lastPerformanceSets(@Param("studentId") Long studentId,
                                                   @Param("before") LocalDateTime before,
                                                   @Param("names") List<String> names);

    /**
     * 训练时长：窗口内学员实测的会话总时长与已记录会话数（未填 duration_min 的不计入）。
     * 用于阶段报告核对训练密度与是否超量。
     */
    @Select("""
            SELECT COALESCE(SUM(duration_min), 0) AS totalDurationMin,
                   COUNT(duration_min)            AS recordedSessions
            FROM t_training_session
            WHERE student_id = #{studentId}
              AND start_time >= #{from} AND start_time < #{to}
            """)
    Map<String, Object> durationStats(@Param("studentId") Long studentId,
                                      @Param("from") LocalDateTime from,
                                      @Param("to") LocalDateTime to);

    /** 组间歇实测均值与样本数（未记录的不计入），用于核对计划 rest_sec 与实际恢复是否偏离。 */
    @Select("""
            SELECT COUNT(*)                            AS restSamples,
                   COALESCE(AVG(rest_actual_sec), 0)   AS avgRestSec,
                   SUM(CASE WHEN duration_sec IS NOT NULL THEN 1 ELSE 0 END) AS timedSets
            FROM t_set_record
            WHERE student_id = #{studentId}
              AND occurred_at >= #{from} AND occurred_at < #{to}
              AND rest_actual_sec IS NOT NULL
            """)
    Map<String, Object> restStats(@Param("studentId") Long studentId,
                                  @Param("from") LocalDateTime from,
                                  @Param("to") LocalDateTime to);
}
