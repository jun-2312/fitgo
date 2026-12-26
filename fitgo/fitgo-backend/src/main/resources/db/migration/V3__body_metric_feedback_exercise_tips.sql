-- V3：身体数据记录、训练后反馈闭环、动作库教学字段（示范链接 / 动作要点 / 常见错误）

CREATE TABLE IF NOT EXISTS t_body_metric (
  metric_id      BIGINT       NOT NULL COMMENT '记录标识（雪花 ID）',
  student_id     BIGINT       NOT NULL COMMENT '所属学员 → DT-01',
  record_date    DATE         NOT NULL COMMENT '测量日期（同一天只保留一条）',
  weight_kg      DECIMAL(5,1) DEFAULT NULL COMMENT '体重 kg 20-300',
  body_fat_pct   DECIMAL(4,1) DEFAULT NULL COMMENT '体脂率 % 3-60',
  waist_cm       DECIMAL(5,1) DEFAULT NULL COMMENT '腰围 cm',
  chest_cm       DECIMAL(5,1) DEFAULT NULL COMMENT '胸围 cm',
  hip_cm         DECIMAL(5,1) DEFAULT NULL COMMENT '臀围 cm',
  arm_cm         DECIMAL(5,1) DEFAULT NULL COMMENT '上臂围 cm',
  thigh_cm       DECIMAL(5,1) DEFAULT NULL COMMENT '大腿围 cm',
  note           VARCHAR(200) DEFAULT NULL COMMENT '备注',
  created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (metric_id),
  UNIQUE KEY uq_body_metric_day (student_id, record_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='身体数据记录｜写入模块 M-02｜学员自助记录体重/体脂/围度';

CREATE TABLE IF NOT EXISTS t_training_feedback (
  feedback_id   BIGINT       NOT NULL COMMENT '记录标识（雪花 ID）',
  relation_id   BIGINT       NOT NULL COMMENT '所属指导关系 → DT-05',
  student_id    BIGINT       NOT NULL COMMENT '学员 → DT-01',
  session_id    BIGINT       DEFAULT NULL COMMENT '关联训练会话（可空）',
  fatigue       TINYINT      DEFAULT NULL COMMENT '主观疲劳 1-10',
  soreness      TINYINT      DEFAULT NULL COMMENT '肌肉酸痛 1-10',
  pain_parts    VARCHAR(100) DEFAULT NULL COMMENT '疼痛部位，逗号分隔；非空即视为疼痛上报',
  note          VARCHAR(500) DEFAULT NULL COMMENT '文字补充',
  status        VARCHAR(20)  NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING 待处理 / HANDLED 已处理',
  reply         VARCHAR(500) DEFAULT NULL COMMENT '教练处理备注',
  handled_at    DATETIME     DEFAULT NULL COMMENT '教练处理时间',
  created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (feedback_id),
  KEY idx_tf_relation (relation_id, status, created_at),
  KEY idx_tf_student (student_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='训练后反馈（疲劳/酸痛/疼痛上报）｜写入模块 M-06｜触发教练通知与待处理闭环';

ALTER TABLE t_exercise
  ADD COLUMN demo_url        VARCHAR(300) DEFAULT NULL COMMENT '动作示范链接（动图或短视频 URL）',
  ADD COLUMN key_points      VARCHAR(500) DEFAULT NULL COMMENT '动作要点 / 教学提示',
  ADD COLUMN common_mistakes VARCHAR(500) DEFAULT NULL COMMENT '常见错误';
