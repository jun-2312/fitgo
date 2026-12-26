-- =====================================================================
-- 迁移：计划动作补充科学字段（热身/替代动作/停止条件/预计时长/目标 RPE）
-- 适用：已在运行的 fitgo 库（幂等：列已存在会报错，可忽略）
-- 执行：mysql -ufitgo -p fitgo < scripts/db/migrate_exercise_fields.sql
-- 说明：全部字段可空，教练不填则沿用默认值；仅作执行提示，不构成诊断或许可结论。
-- =====================================================================
SET NAMES utf8mb4;

ALTER TABLE t_plan_exercise
  ADD COLUMN warmup                VARCHAR(200) DEFAULT NULL COMMENT '热身建议，执行前提示',
  ADD COLUMN substitute            VARCHAR(200) DEFAULT NULL COMMENT '低暴露替代动作，无法完成或不适时采用',
  ADD COLUMN stop_condition        VARCHAR(200) DEFAULT NULL COMMENT '停止条件，如尖锐痛/眩晕/异常气短立即停止',
  ADD COLUMN expected_duration_sec INT          DEFAULT NULL COMMENT '预计完成时长（秒），仅用于安排时间',
  ADD COLUMN rpe_target            DECIMAL(3,1) DEFAULT NULL COMMENT '目标自觉强度 RPE 1-10，可与打卡实测对照';
