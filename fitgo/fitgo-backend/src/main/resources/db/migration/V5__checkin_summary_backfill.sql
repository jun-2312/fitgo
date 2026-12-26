-- 一次性回填 t_checkin_summary（打卡汇总快照）：
-- 早期打卡没有写入汇总快照，或旧口径下 planned_sets 被 done_sets 兜底，导致完课率 / 趋势 / 连续天数偏差。
-- 口径与 CheckinCommandServiceImpl.recalcSummaryForDay 保持一致，可重复执行（幂等）：
--   done_sets / volume_kg   ← t_set_record 按学员 + 发生日期聚合
--   planned_sets            ← 当日已完成（DONE）常规日课的计划组数；无计划日按实练组数兜底
--   execution_rate          ← min(100, done * 100 / planned)
--   streak_days             ← 连续自然日有汇总即递增；暂停期无记录的日子跳过不中断
-- 不修改历史 V1~V4 脚本。

DROP TEMPORARY TABLE IF EXISTS tmp_backfill_day_stat;
CREATE TEMPORARY TABLE tmp_backfill_day_stat AS
SELECT r.student_id,
       DATE(r.occurred_at) AS stat_date,
       COUNT(*) AS done_sets,
       ROUND(SUM(r.weight_kg * r.reps), 1) AS volume_kg
FROM t_set_record r
GROUP BY r.student_id, DATE(r.occurred_at);

DROP TEMPORARY TABLE IF EXISTS tmp_backfill_planned_raw;
CREATE TEMPORARY TABLE tmp_backfill_planned_raw AS
SELECT gr.student_id,
       ds.train_date AS stat_date,
       tp.version_no,
       SUM(pe.sets) AS planned_sets
FROM t_daily_schedule ds
JOIN t_training_plan tp ON tp.plan_id = ds.plan_id
JOIN t_guidance_relation gr ON gr.relation_id = tp.relation_id
JOIN t_plan_exercise pe ON pe.schedule_id = ds.schedule_id
WHERE ds.schedule_status = 'DONE'
  AND ds.week_no > 0
  AND tp.status IN ('DISPATCHED', 'ARCHIVED')
GROUP BY gr.student_id, ds.train_date, tp.version_no;

DROP TEMPORARY TABLE IF EXISTS tmp_backfill_day_plan;
CREATE TEMPORARY TABLE tmp_backfill_day_plan AS
SELECT t.student_id, t.stat_date, SUM(t.planned_sets) AS planned_sets
FROM (
  SELECT x.student_id, x.stat_date, x.planned_sets,
         ROW_NUMBER() OVER (PARTITION BY x.student_id, x.stat_date ORDER BY x.version_no DESC) AS rn
  FROM tmp_backfill_planned_raw x
) t
WHERE t.rn = 1
GROUP BY t.student_id, t.stat_date;

-- 1) 已有汇总行按原始组次重算（修正早期缺失或口径漂移）
UPDATE t_checkin_summary s
LEFT JOIN tmp_backfill_day_stat d ON d.student_id = s.student_id AND d.stat_date = s.stat_date
LEFT JOIN tmp_backfill_day_plan p ON p.student_id = s.student_id AND p.stat_date = s.stat_date
SET s.done_sets = COALESCE(d.done_sets, 0),
    s.volume_kg = COALESCE(d.volume_kg, 0),
    s.planned_sets = CASE WHEN COALESCE(p.planned_sets, 0) > 0 THEN p.planned_sets
                          ELSE COALESCE(d.done_sets, 0) END,
    s.execution_rate = CASE
        WHEN COALESCE(p.planned_sets, 0) > 0
            THEN LEAST(100, ROUND(COALESCE(d.done_sets, 0) * 100.0 / p.planned_sets, 1))
        WHEN COALESCE(d.done_sets, 0) > 0 THEN 100.0
        ELSE 0 END,
    s.synced_to_coach_at = COALESCE(s.synced_to_coach_at, NOW()),
    s.updated_at = NOW();

-- 2) 当天已无任何组次记录的汇总行清理掉（与撤回最后一组时的口径一致）
DELETE s FROM t_checkin_summary s
LEFT JOIN tmp_backfill_day_stat d ON d.student_id = s.student_id AND d.stat_date = s.stat_date
WHERE d.done_sets IS NULL OR d.done_sets = 0;

-- 3) 补写缺失的汇总行（只补有实际组次记录的日期）
SET @max_summary_id = (SELECT COALESCE(MAX(summary_id), 0) FROM t_checkin_summary);
INSERT INTO t_checkin_summary
  (summary_id, student_id, stat_date, planned_sets, done_sets, execution_rate, volume_kg,
   streak_days, synced_to_coach_at, created_at, updated_at)
SELECT @max_summary_id + ROW_NUMBER() OVER (ORDER BY d.student_id, d.stat_date),
       d.student_id,
       d.stat_date,
       CASE WHEN COALESCE(p.planned_sets, 0) > 0 THEN p.planned_sets ELSE d.done_sets END,
       d.done_sets,
       CASE WHEN COALESCE(p.planned_sets, 0) > 0
            THEN LEAST(100, ROUND(d.done_sets * 100.0 / p.planned_sets, 1))
            ELSE 100.0 END,
       d.volume_kg,
       0,
       NOW(), NOW(), NOW()
FROM tmp_backfill_day_stat d
LEFT JOIN tmp_backfill_day_plan p ON p.student_id = d.student_id AND p.stat_date = d.stat_date
WHERE d.done_sets > 0
  AND NOT EXISTS (
    SELECT 1 FROM t_checkin_summary s
    WHERE s.student_id = d.student_id AND s.stat_date = d.stat_date
  );

-- 4) 连续打卡天数按完整时间线重算：有汇总的日子连续累加；无记录且非暂停日会中断；暂停期跳过不中断
UPDATE t_checkin_summary s
JOIN (
  WITH RECURSIVE
    bounds AS (
      SELECT student_id, MIN(stat_date) AS min_date,
             GREATEST(MAX(stat_date), CURDATE()) AS max_date
      FROM t_checkin_summary
      GROUP BY student_id
    ),
    days AS (
      SELECT student_id, min_date AS d, max_date FROM bounds
      UNION ALL
      SELECT student_id, DATE_ADD(d, INTERVAL 1 DAY), max_date
      FROM days WHERE d < max_date
    ),
    flags AS (
      SELECT dy.student_id, dy.d AS stat_date,
             (SELECT COUNT(*) FROM t_checkin_summary cs
               WHERE cs.student_id = dy.student_id AND cs.stat_date = dy.d) AS has_rec,
             (SELECT COUNT(*) FROM t_relation_pause rp
                JOIN t_guidance_relation gr ON gr.relation_id = rp.relation_id
               WHERE gr.student_id = dy.student_id
                 AND rp.pause_start < DATE_ADD(dy.d, INTERVAL 1 DAY)
                 AND (rp.pause_end IS NULL OR rp.pause_end > dy.d)) AS is_pause
      FROM days dy
    ),
    marked AS (
      SELECT student_id, stat_date, has_rec,
             SUM(CASE WHEN has_rec = 0 AND is_pause = 0 THEN 1 ELSE 0 END)
               OVER (PARTITION BY student_id ORDER BY stat_date
                     ROWS BETWEEN UNBOUNDED PRECEDING AND CURRENT ROW) AS grp
      FROM flags
    ),
    streaks AS (
      SELECT student_id, stat_date, has_rec,
             SUM(has_rec) OVER (PARTITION BY student_id, grp ORDER BY stat_date
                                ROWS BETWEEN UNBOUNDED PRECEDING AND CURRENT ROW) AS streak
      FROM marked
    )
  SELECT student_id, stat_date, streak FROM streaks WHERE has_rec > 0
) x ON x.student_id = s.student_id AND x.stat_date = s.stat_date
SET s.streak_days = x.streak;

DROP TEMPORARY TABLE IF EXISTS tmp_backfill_day_stat;
DROP TEMPORARY TABLE IF EXISTS tmp_backfill_planned_raw;
DROP TEMPORARY TABLE IF EXISTS tmp_backfill_day_plan;
