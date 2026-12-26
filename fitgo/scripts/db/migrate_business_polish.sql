-- 业务完善批次迁移（可重复执行前请先看 information_schema 判断）
SET NAMES utf8mb4;

-- 1) 计划开局日期：第 1 周开局日之前的星期几固定不可排课
ALTER TABLE t_training_plan ADD COLUMN start_date DATE DEFAULT NULL COMMENT '开局日期' AFTER weekly_days;

-- 2) 打卡实际替换动作
ALTER TABLE t_set_record ADD COLUMN actual_exercise VARCHAR(60) DEFAULT NULL COMMENT '本次实际做的动作' AFTER rpe;

-- 3) 复盘结论按周期落库
CREATE TABLE IF NOT EXISTS t_review_conclusion (
  conclusion_id   BIGINT        NOT NULL,
  relation_id     BIGINT        NOT NULL,
  cycle_no        INT           NOT NULL DEFAULT 1,
  coach_id        BIGINT        NOT NULL,
  content         VARCHAR(2000) NOT NULL,
  created_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (conclusion_id),
  UNIQUE KEY uq_review_cycle (relation_id, cycle_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='周期复盘结论';

-- 4) 学员评价按周期落库
CREATE TABLE IF NOT EXISTS t_evaluation (
  evaluation_id   BIGINT        NOT NULL,
  relation_id     BIGINT        NOT NULL,
  cycle_no        INT           NOT NULL DEFAULT 1,
  student_id      BIGINT        NOT NULL,
  coach_id        BIGINT        NOT NULL,
  score           TINYINT       NOT NULL,
  content         VARCHAR(1000) DEFAULT NULL,
  created_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (evaluation_id),
  UNIQUE KEY uq_eval_cycle (relation_id, cycle_no),
  KEY idx_eval_coach (coach_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='学员评价教练';

-- 5) 站内消息持久化
CREATE TABLE IF NOT EXISTS t_notification (
  notification_id BIGINT        NOT NULL,
  user_id         BIGINT        NOT NULL,
  event_type      VARCHAR(30)   NOT NULL,
  content         VARCHAR(500)  NOT NULL,
  read_at         DATETIME      DEFAULT NULL,
  created_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (notification_id),
  KEY idx_notification_user (user_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='站内消息';
