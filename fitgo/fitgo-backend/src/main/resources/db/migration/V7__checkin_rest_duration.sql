-- 训练时长与组间歇实测值（健身业务：计时动作进步、超量核对）
-- 幂等：用 information_schema 判列，避免 scripts/db/schema.sql 已带列时重复 ADD 导致启动失败。
SET @s1 = (SELECT IF(COUNT(*) = 0,
  'ALTER TABLE t_training_session ADD COLUMN duration_min INT DEFAULT NULL COMMENT ''本次训练总时长（分钟，学员实测；NULL=未记录）'' AFTER total_volume_kg',
  'SELECT 1') FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_training_session' AND COLUMN_NAME = 'duration_min');
PREPARE st1 FROM @s1;
EXECUTE st1;
DEALLOCATE PREPARE st1;

SET @s2 = (SELECT IF(COUNT(*) = 0,
  'ALTER TABLE t_set_record ADD COLUMN rest_actual_sec INT DEFAULT NULL COMMENT ''该组后实测组间歇（秒，0-1800；NULL=未记录）'' AFTER rpe',
  'SELECT 1') FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_set_record' AND COLUMN_NAME = 'rest_actual_sec');
PREPARE st2 FROM @s2;
EXECUTE st2;
DEALLOCATE PREPARE st2;

SET @s3 = (SELECT IF(COUNT(*) = 0,
  'ALTER TABLE t_set_record ADD COLUMN duration_sec INT DEFAULT NULL COMMENT ''计时动作本组实际用时（秒，0-3600；NULL=按次数记录）'' AFTER rest_actual_sec',
  'SELECT 1') FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_set_record' AND COLUMN_NAME = 'duration_sec');
PREPARE st3 FROM @s3;
EXECUTE st3;
DEALLOCATE PREPARE st3;
