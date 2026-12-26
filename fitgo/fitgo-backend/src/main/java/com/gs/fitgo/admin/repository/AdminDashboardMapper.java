package com.gs.fitgo.admin.repository;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * M-08 运营看板只读聚合：全部是 COUNT / GROUP BY 级别的汇总 SQL，不返回任何体测数值、打卡明细或手机号（IDX-07 脱敏）。
 * 只读，不写任何表；写入仍归各表所属模块。
 */
@Mapper
public interface AdminDashboardMapper {

    /** 学员规模：总数与正常状态数。 */
    @Select("SELECT COUNT(*) AS total, COALESCE(SUM(CASE WHEN account_status = 'NORMAL' THEN 1 ELSE 0 END), 0) AS normal FROM t_student")
    Map<String, Object> studentStats();

    /** 指导关系状态分布（RS_01～RS_07）。 */
    @Select("SELECT relation_status AS status, COUNT(*) AS cnt FROM t_guidance_relation GROUP BY relation_status")
    List<Map<String, Object>> relationStatusCounts();

    /** 调休申请状态分布（PENDING / APPROVED / REJECTED / CANCELLED）。 */
    @Select("SELECT status, COUNT(*) AS cnt FROM t_schedule_adjust GROUP BY status")
    List<Map<String, Object>> adjustStatusCounts();

    /** 观察窗内按天的实练组数与当日有打卡的学员数（分子口径，取自打卡汇总快照）。 */
    @Select("""
            SELECT DATE_FORMAT(stat_date, '%Y-%m-%d') AS statDate,
                   COALESCE(SUM(done_sets), 0)        AS doneSets,
                   COUNT(DISTINCT CASE WHEN done_sets > 0 THEN student_id END) AS activeStudents
            FROM t_checkin_summary
            WHERE stat_date >= #{from} AND stat_date <= #{today}
            GROUP BY DATE_FORMAT(stat_date, '%Y-%m-%d')
            ORDER BY statDate
            """)
    List<Map<String, Object>> dailyTrend(@Param("from") LocalDate from, @Param("today") LocalDate today);

    /**
     * 观察窗内按天的「应练组数」：直接来自已派发计划（含已归档版本）的日课动作组数之和，
     * 只统计应练日期不晚于今天的日课——未来日期不计、未打卡的应练日也照常计入分母；
     * 排除暂停期整天豁免的日课与补录日课（week_no=0）；同一学员同一天多版本只取最新版本，避免重复计入。
     */
    @Select("""
            SELECT DATE_FORMAT(x.train_date, '%Y-%m-%d') AS statDate,
                   COALESCE(SUM(x.day_sets), 0) AS plannedSets
            FROM (
              SELECT ds.train_date,
                     (SELECT COALESCE(SUM(pe.sets), 0) FROM t_plan_exercise pe
                       WHERE pe.schedule_id = ds.schedule_id) AS day_sets,
                     ROW_NUMBER() OVER (PARTITION BY tp.relation_id, ds.train_date
                                        ORDER BY tp.version_no DESC, ds.created_at DESC) AS rn
              FROM t_daily_schedule ds
              JOIN t_training_plan tp ON tp.plan_id = ds.plan_id
              WHERE tp.status IN ('DISPATCHED', 'ARCHIVED')
                AND ds.week_no > 0
                AND ds.train_date >= #{from} AND ds.train_date <= #{today}
                AND NOT EXISTS (
                  SELECT 1 FROM t_relation_pause rp
                  WHERE rp.relation_id = tp.relation_id
                    AND rp.pause_start < DATE_ADD(ds.train_date, INTERVAL 1 DAY)
                    AND (rp.pause_end IS NULL OR rp.pause_end > ds.train_date)
                )
            ) x
            WHERE x.rn = 1
            GROUP BY DATE_FORMAT(x.train_date, '%Y-%m-%d')
            ORDER BY statDate
            """)
    List<Map<String, Object>> dailyPlanned(@Param("from") LocalDate from, @Param("today") LocalDate today);

    /** 观察窗内「应练日期 ≤ 今天」的计划组数合计（完课率分母，口径与 dailyPlanned 一致）。 */
    @Select("""
            SELECT COALESCE(SUM(x.day_sets), 0) AS plannedSets
            FROM (
              SELECT ds.schedule_id,
                     (SELECT COALESCE(SUM(pe.sets), 0) FROM t_plan_exercise pe
                       WHERE pe.schedule_id = ds.schedule_id) AS day_sets,
                     ROW_NUMBER() OVER (PARTITION BY tp.relation_id, ds.train_date
                                        ORDER BY tp.version_no DESC, ds.created_at DESC) AS rn
              FROM t_daily_schedule ds
              JOIN t_training_plan tp ON tp.plan_id = ds.plan_id
              WHERE tp.status IN ('DISPATCHED', 'ARCHIVED')
                AND ds.week_no > 0
                AND ds.train_date >= #{from} AND ds.train_date <= #{today}
                AND NOT EXISTS (
                  SELECT 1 FROM t_relation_pause rp
                  WHERE rp.relation_id = tp.relation_id
                    AND rp.pause_start < DATE_ADD(ds.train_date, INTERVAL 1 DAY)
                    AND (rp.pause_end IS NULL OR rp.pause_end > ds.train_date)
                )
            ) x
            WHERE x.rn = 1
            """)
    Map<String, Object> windowPlannedSets(@Param("from") LocalDate from, @Param("today") LocalDate today);

    /** 观察窗内的实练组数合计（完课率分子，只统计今天及以前的打卡汇总）。 */
    @Select("""
            SELECT COALESCE(SUM(done_sets), 0) AS doneSets
            FROM t_checkin_summary
            WHERE stat_date >= #{from} AND stat_date <= #{today}
            """)
    Map<String, Object> windowDoneSets(@Param("from") LocalDate from, @Param("today") LocalDate today);

    /** 教练负荷：已通过资质教练按在服学员数降序取前 6（只给姓名与计数，不含手机号）。 */
    @Select("""
            SELECT coach_id AS coachId, display_name AS displayName, active_student_cnt AS activeStudentCnt,
                   service_status AS serviceStatus
            FROM t_coach
            WHERE cert_status = 'PASSED'
            ORDER BY active_student_cnt DESC, coach_id ASC
            LIMIT 6
            """)
    List<Map<String, Object>> coachLoad();

    @Select("SELECT account_status FROM t_student WHERE student_id = #{studentId}")
    String studentAccountStatus(@Param("studentId") Long studentId);

    /** 学员列表（脱敏：不返回加密手机号）；keyword 匹配姓名/昵称/学员 ID，分页返回。 */
    @Select("""
            SELECT s.student_id AS studentId, s.nickname, s.real_name AS realName, s.gender,
                   s.account_status AS accountStatus, s.created_at AS createdAt, s.last_login_at AS lastLoginAt,
                   (SELECT r.relation_status FROM t_guidance_relation r
                     WHERE r.student_id = s.student_id ORDER BY r.created_at DESC, r.relation_id DESC LIMIT 1) AS relationStatus,
                   (SELECT c.display_name FROM t_guidance_relation r JOIN t_coach c ON c.coach_id = r.coach_id
                     WHERE r.student_id = s.student_id ORDER BY r.created_at DESC, r.relation_id DESC LIMIT 1) AS coachName
            FROM t_student s
            WHERE (#{kw} IS NULL OR #{kw} = '' OR s.nickname LIKE CONCAT('%', #{kw}, '%')
                   OR s.real_name LIKE CONCAT('%', #{kw}, '%') OR CAST(s.student_id AS CHAR) LIKE CONCAT('%', #{kw}, '%'))
            ORDER BY s.created_at DESC, s.student_id DESC
            LIMIT #{size} OFFSET #{offset}
            """)
    List<Map<String, Object>> studentsPage(@Param("kw") String keyword,
                                           @Param("size") int size, @Param("offset") long offset);

    /** 学员列表总数（与 studentsPage 同一过滤条件）。 */
    @Select("""
            SELECT COUNT(*) FROM t_student s
            WHERE (#{kw} IS NULL OR #{kw} = '' OR s.nickname LIKE CONCAT('%', #{kw}, '%')
                   OR s.real_name LIKE CONCAT('%', #{kw}, '%') OR CAST(s.student_id AS CHAR) LIKE CONCAT('%', #{kw}, '%'))
            """)
    long countStudents(@Param("kw") String keyword);

    /** 互动/反馈列表（点评、督促、提问、回复），供管理员查看治理，分页返回。 */
    @Select("""
            SELECT f.feedback_id AS feedbackId, f.relation_id AS relationId, f.sender_role AS senderRole,
                   f.ref_type AS refType, f.msg_type AS msgType, f.content,
                   DATE_FORMAT(f.created_at, '%Y-%m-%d %H:%i') AS createdAt,
                   c.display_name AS coachName, COALESCE(NULLIF(s.real_name, ''), s.nickname) AS studentName
            FROM t_feedback f
            LEFT JOIN t_guidance_relation r ON r.relation_id = f.relation_id
            LEFT JOIN t_coach c ON c.coach_id = r.coach_id
            LEFT JOIN t_student s ON s.student_id = r.student_id
            ORDER BY f.created_at DESC, f.feedback_id DESC
            LIMIT #{size} OFFSET #{offset}
            """)
    List<Map<String, Object>> feedbackPage(@Param("size") int size, @Param("offset") long offset);

    /** 互动/反馈总数。 */
    @Select("SELECT COUNT(*) FROM t_feedback")
    long countFeedback();

    /** 学员评价教练明细（按周期存档），分页返回。 */
    @Select("""
            SELECT e.evaluation_id AS evaluationId, e.relation_id AS relationId, e.cycle_no AS cycleNo,
                   e.score, e.content, DATE_FORMAT(e.created_at, '%Y-%m-%d %H:%i') AS createdAt,
                   c.display_name AS coachName, COALESCE(NULLIF(s.real_name, ''), s.nickname) AS studentName
            FROM t_evaluation e
            LEFT JOIN t_coach c ON c.coach_id = e.coach_id
            LEFT JOIN t_student s ON s.student_id = e.student_id
            ORDER BY e.created_at DESC, e.evaluation_id DESC
            LIMIT #{size} OFFSET #{offset}
            """)
    List<Map<String, Object>> evaluationsPage(@Param("size") int size, @Param("offset") long offset);

    /** 学员评价总数。 */
    @Select("SELECT COUNT(*) FROM t_evaluation")
    long countEvaluations();

    /** 教练评分聚合：均分 + 评价条数。 */
    @Select("""
            SELECT e.coach_id AS coachId, c.display_name AS coachName,
                   ROUND(AVG(e.score), 1) AS avgScore, COUNT(*) AS cnt
            FROM t_evaluation e LEFT JOIN t_coach c ON c.coach_id = e.coach_id
            GROUP BY e.coach_id, c.display_name
            ORDER BY avgScore DESC, cnt DESC
            """)
    List<Map<String, Object>> coachRatings();

    /** 公告推送对象：正常状态学员 + 资质通过的教练。 */
    @Select("""
            SELECT student_id AS userId FROM t_student WHERE account_status = 'NORMAL'
            UNION ALL
            SELECT coach_id AS userId FROM t_coach WHERE cert_status = 'PASSED'
            """)
    List<Long> broadcastUserIds();
}
