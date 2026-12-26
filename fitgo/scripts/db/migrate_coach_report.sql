-- =====================================================================
-- 迁移：教练个人画像字段 + 阶段报告批注/主观反馈
-- 适用：已在运行的 fitgo 库（幂等脚本，重复执行只会报「列已存在」可忽略）
-- 执行：mysql -ufitgo -p fitgo < scripts/db/migrate_coach_report.sql
-- =====================================================================
SET NAMES utf8mb4;

-- 1. 教练画像：t_coach 增加可编辑字段（教练个人中心）
ALTER TABLE t_coach
  ADD COLUMN intro VARCHAR(500) DEFAULT NULL COMMENT '个人简介，教练自行维护',
  ADD COLUMN years_of_exp INT DEFAULT NULL COMMENT '从业年限，用于学员端展示',
  ADD COLUMN specialty_tags VARCHAR(300) DEFAULT NULL COMMENT '擅长领域多选，JSON 数组',
  ADD COLUMN audience_tags VARCHAR(300) DEFAULT NULL COMMENT '擅长人群/目标多选，JSON 数组';

-- 2. 阶段报告的双向反馈：教练批注 + 学员主观反馈
--    一条报告（cycle_id = 关系/周期）下可多条，展示取最新；不覆盖历史，便于追溯
CREATE TABLE IF NOT EXISTS t_report_feedback (
  feedback_id   BIGINT       NOT NULL COMMENT '记录标识',
  relation_id   BIGINT       NOT NULL COMMENT '所属关系 → DT-05',
  cycle_id      BIGINT       NOT NULL COMMENT '报告/周期标识，与 API-26 的 cycleId 同源',
  author_role   VARCHAR(20)  NOT NULL COMMENT 'COACH 教练批注 / STUDENT 学员主观反馈',
  author_id     BIGINT       NOT NULL COMMENT '作者标识',
  fatigue       TINYINT      DEFAULT NULL COMMENT '主观疲劳 1-10，仅学员',
  soreness      TINYINT      DEFAULT NULL COMMENT '肌肉酸痛 1-10，仅学员',
  sleep_hours   DECIMAL(3,1) DEFAULT NULL COMMENT '平均睡眠小时，仅学员',
  pain_parts    VARCHAR(100) DEFAULT NULL COMMENT '疼痛部位，逗号分隔，仅学员',
  content       VARCHAR(1000) DEFAULT NULL COMMENT '文字内容',
  created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (feedback_id),
  KEY idx_report_feedback_cycle (relation_id, cycle_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='DT-15 阶段报告批注与主观反馈｜写入模块 M-07｜API-26 附属';
