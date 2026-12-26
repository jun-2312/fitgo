-- 教练计划模板：把常用周计划存为模板，一键套用到新学员（自动按周展开为草稿，沿用渐进 / 复制规则）。
-- 内容以 JSON 快照落库（PlanWeekDTO 列表 + 动作明细），避免与计划版本表互相引用。
CREATE TABLE IF NOT EXISTS t_plan_template (
  template_id    BIGINT       NOT NULL COMMENT '模板标识',
  coach_id       BIGINT       NOT NULL COMMENT '归属教练 → t_coach',
  name           VARCHAR(60)  NOT NULL COMMENT '模板名称',
  note           VARCHAR(200) DEFAULT NULL COMMENT '使用说明',
  total_weeks    INT          NOT NULL DEFAULT 4 COMMENT '训练周期 1-52',
  weekly_days    TINYINT      NOT NULL DEFAULT 3 COMMENT '每周训练日 1-7',
  split_pattern  VARCHAR(30)  NOT NULL DEFAULT '全身分化',
  content_json   MEDIUMTEXT   NOT NULL COMMENT '按周内容快照（PlanWeekDTO 列表，含动作明细）',
  created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (template_id),
  KEY idx_template_coach (coach_id, updated_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='教练计划模板（常用周计划一键套用）｜写入模块 M-04';
