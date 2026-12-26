-- =====================================================================
-- 健行 FitGo 建库脚本（批次 0）
-- MySQL 8 / utf8mb4 / InnoDB / 时区 Asia/Shanghai
-- 主键统一雪花 ID（BIGINT，由 common.util.SnowflakeId 生成），不使用数据库自增
-- 14 张表按外键依赖分 5 段（末尾另有两张附属字典/流程表：t_schedule_adjust、t_exercise）；外键在应用层由 Service 校验，数据库层以索引承载，不使用级联删除
-- 每张表仅由一个模块写入（见 COMMENT），满足 ArchUnit 第三道约束
-- 敏感字段（手机号、健康限制、照片元数据、授权清单）AES-256-GCM 加密；口令 BCrypt(cost=10)
-- =====================================================================
SET NAMES utf8mb4;
SET time_zone = '+08:00';

-- ---------------------------------------------------------------------
-- 段 1/5：账号与教练（DT-01、DT-04）
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS t_student (
  student_id      BIGINT       NOT NULL COMMENT '学员唯一标识（雪花 ID）',
  phone           VARCHAR(128) NOT NULL COMMENT '手机号，AES-256-GCM 加密存储，展示时脱敏',
  phone_digest    VARCHAR(64)  NOT NULL COMMENT '手机号不可逆摘要，用于唯一性与登录匹配',
  password_hash   VARCHAR(100) NOT NULL COMMENT 'BCrypt 哈希，禁止明文',
  nickname        VARCHAR(50)  DEFAULT NULL COMMENT '昵称',
  real_name       VARCHAR(30)  DEFAULT NULL COMMENT '真实姓名，教练可见；留空时展示昵称',
  gender          VARCHAR(10)  DEFAULT NULL COMMENT 'MALE 男 / FEMALE 女 / SECRET 不透露',
  birth_date      DATE         DEFAULT NULL COMMENT '出生日期；年龄由该字段实时计算，不冗余存储',
  avatar_key      VARCHAR(160) DEFAULT NULL COMMENT '头像对象 key（私有读，带时效签名访问）',
  account_status  VARCHAR(20)  NOT NULL COMMENT 'NORMAL 正常 / FROZEN 冻结 / CANCELLED 已注销',
  created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '注册时间',
  updated_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  last_login_at   DATETIME     DEFAULT NULL COMMENT '最近登录时间',
  PRIMARY KEY (student_id),
  UNIQUE KEY uq_student_phone_digest (phone_digest)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='DT-01 学员账号与账号状态｜写入模块 M-01｜API-01~03';

CREATE TABLE IF NOT EXISTS t_coach (
  coach_id            BIGINT       NOT NULL COMMENT '教练标识',
  phone               VARCHAR(128) NOT NULL COMMENT '登录手机号，加密存储',
  phone_digest        VARCHAR(64)  NOT NULL COMMENT '手机号不可逆摘要',
  password_hash       VARCHAR(100) NOT NULL DEFAULT '' COMMENT 'BCrypt 哈希，密码主认证（NFR-S）',
  cert_no             VARCHAR(50)  NOT NULL COMMENT '资质证书编号',
  display_name        VARCHAR(50)  NOT NULL DEFAULT '' COMMENT '教练展示姓名（对外可见，不含手机号等隐私）',
  cert_status         VARCHAR(20)  NOT NULL COMMENT 'PENDING 待审 / PASSED 通过 / REJECTED 驳回 / EXPIRED 失效',
  specialty           VARCHAR(100) DEFAULT NULL COMMENT '擅长方向（展示列，由教练个人中心的多选标签拼接）',
  intro               VARCHAR(500) DEFAULT NULL COMMENT '个人简介，教练自行维护',
  avatar_key          VARCHAR(160) DEFAULT NULL COMMENT '头像对象 key（私有读，带时效签名访问）',
  years_of_exp        INT          DEFAULT NULL COMMENT '从业年限，学员端展示',
  specialty_tags      VARCHAR(300) DEFAULT NULL COMMENT '擅长领域多选，JSON 数组',
  audience_tags       VARCHAR(300) DEFAULT NULL COMMENT '擅长人群／目标多选，JSON 数组',
  active_student_cnt  INT          NOT NULL DEFAULT 0 COMMENT '服务中学员数 0-20，与 DT-05 保持一致（C3）',
  service_status      VARCHAR(20)  NOT NULL COMMENT 'AVAILABLE 可接收 / UNAVAILABLE 暂不可接收 / DISABLED 停用',
  created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (coach_id),
  UNIQUE KEY uq_coach_phone_digest (phone_digest),
  KEY idx_coach_status (cert_status, service_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='DT-04 认证教练与资质状态｜写入模块 M-08｜API-06/30';

-- ---------------------------------------------------------------------
-- 段 2/5：画像与目标基线（DT-02、DT-03）
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS t_profile (
  profile_id      BIGINT       NOT NULL COMMENT '画像记录标识',
  student_id      BIGINT       NOT NULL COMMENT '所属学员 → DT-01',
  height_cm       DECIMAL(5,1) DEFAULT NULL COMMENT '身高 100-250',
  weight_kg       DECIMAL(5,1) DEFAULT NULL COMMENT '体重 20-300',
  body_fat_pct    DECIMAL(4,1) DEFAULT NULL COMMENT '体脂率 3-60，可空',
  training_years  DECIMAL(3,1) DEFAULT NULL COMMENT '训练年限 0-60，由 training_months 折算保留兼容',
  weekly_days     TINYINT      DEFAULT NULL COMMENT '每周可用天数 1-7',
  has_training_base TINYINT    DEFAULT NULL COMMENT '是否有系统训练基础：1 有 / 0 无',
  training_months INT          DEFAULT NULL COMMENT '累计系统训练时长（月）0-720，由天/月/年折算',
  training_freq_per_week TINYINT DEFAULT NULL COMMENT '近 3 个月实际训练频率（天/周）0-7',
  body_shape      VARCHAR(20)  DEFAULT NULL COMMENT '体型自评：RECTANGLE 直筒/PEAR 梨型/HOURGLASS 沙漏/APPLE 苹果/UNKNOWN 不确定；仅作参考，不用于局部减脂判断',
  target_muscles  VARCHAR(120) DEFAULT NULL COMMENT '希望改善的目标肌群，逗号分隔且有序（第 1 项优先），最多 3 项',
  joint_flags     VARCHAR(512) DEFAULT NULL COMMENT '关节/部位限制编码，AES 加密；格式 KNEE:INJURY,LOW_BACK:MILD；须单独同意后才有值；仅作降强度与动作提示，不构成诊断',
  health_limit    VARCHAR(512) DEFAULT NULL COMMENT '健康限制，AES 加密；须单独同意后才有值；仅降强度提示，不构成诊断结论',
  level_tag       VARCHAR(30)  NOT NULL COMMENT '训练水平标签：初级/中级/高级（FR-02.1 自动生成）',
  goal_tendency   VARCHAR(30)  DEFAULT NULL COMMENT '目标倾向标签：增肌/减脂/体能提升/习惯养成',
  version_no      INT          NOT NULL COMMENT '画像版本号，历史只读',
  is_active       TINYINT      NOT NULL DEFAULT 0 COMMENT '是否生效，同一学员仅一条为 1',
  active_flag     TINYINT      GENERATED ALWAYS AS (IF(is_active = 1, 1, NULL)) STORED,
  created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (profile_id),
  UNIQUE KEY uq_profile_version (student_id, version_no),
  UNIQUE KEY uq_profile_active (student_id, active_flag),
  KEY idx_profile_student (student_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='DT-02 个人画像与体测数据（含历史版本）｜写入模块 M-02｜API-04/05/12';

CREATE TABLE IF NOT EXISTS t_goal_baseline (
  baseline_id      BIGINT       NOT NULL COMMENT '基线标识',
  student_id       BIGINT       NOT NULL COMMENT '所属学员 → DT-01',
  goal_type        VARCHAR(20)  NOT NULL COMMENT 'FAT_LOSS 减脂 / MUSCLE_GAIN 增肌 / CONDITIONING 体能提升 / HABIT 习惯养成',
  target_value     DECIMAL(8,1) DEFAULT NULL COMMENT '目标数值（可量化起点）',
  expected_weeks   INT          NOT NULL COMMENT '期望周期 1-52',
  baseline_at      DATETIME     NOT NULL COMMENT '基线生成时间',
  is_active        TINYINT      NOT NULL DEFAULT 0 COMMENT '是否生效，同一学员仅一条为 1',
  active_flag      TINYINT      GENERATED ALWAYS AS (IF(is_active = 1, 1, NULL)) STORED,
  calibrated_from  BIGINT       DEFAULT NULL COMMENT '来源基线，用于目标校准留痕（不覆盖原记录）',
  created_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (baseline_id),
  UNIQUE KEY uq_baseline_active (student_id, active_flag),
  KEY idx_baseline_student (student_id, baseline_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='DT-03 目标基线（每人 1 条生效＋历史）｜写入模块 M-02｜API-04/05';

-- ---------------------------------------------------------------------
-- 段 3/5：指导关系（DT-05）—— 全系统枢纽
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS t_guidance_relation (
  relation_id             BIGINT       NOT NULL COMMENT '关系标识',
  student_id              BIGINT       NOT NULL COMMENT '学员 → DT-01',
  coach_id                BIGINT       NOT NULL COMMENT '教练 → DT-04',
  relation_status         VARCHAR(20)  NOT NULL COMMENT 'RS-01 未绑定 / RS-02 申请中或已被邀请 / RS-03 双向确认＋数据授权 / RS-04 服务中 / RS-05 暂停 / RS-06 周期复盘 / RS-07 已解绑',
  source_type             VARCHAR(20)  NOT NULL COMMENT 'STUDENT_APPLY 学员申请 / COACH_INVITE 教练邀请',
  applicant_confirmed_at  DATETIME     DEFAULT NULL,
  invitee_confirmed_at    DATETIME     DEFAULT NULL,
  cycle_no                INT          NOT NULL DEFAULT 1 COMMENT '第几训练周期',
  started_at              DATETIME     DEFAULT NULL,
  ended_at                DATETIME     DEFAULT NULL,
  end_reason              VARCHAR(100) DEFAULT NULL COMMENT '终止原因，解绑时必填',
  created_at              DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at              DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  -- IDX-01 关系唯一性：生成列模拟部分唯一索引。注意列定义必须位于所有索引定义之前
  active_flag             TINYINT      GENERATED ALWAYS AS (IF(relation_status IN ('RS_04','RS_06'), 1, NULL)) STORED,
  PRIMARY KEY (relation_id),
  KEY idx_relation_student (student_id, relation_status),
  KEY idx_relation_coach (coach_id, relation_status),
  -- 学员同时最多一条 RS-04／RS-06 关系（CS-03）
  UNIQUE KEY uq_relation_active_student (student_id, active_flag),
  -- 教练—学员 1 对 1 不重复；教练服务上限 20 人由 C3（t_coach.active_student_cnt）保证，不用唯一索引限制教练侧
  UNIQUE KEY uq_relation_active_pair (coach_id, student_id, active_flag)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='DT-05 指导关系与状态机（RS-01~07 / T-01~10）｜写入模块 M-03｜API-06~11/29';

-- ---------------------------------------------------------------------
-- 段 4/5：授权项与计划版本（DT-06、DT-07）
-- ---------------------------------------------------------------------
-- 附属：关系暂停区间（RS_04↔RS_05 每次暂停一行，pause_end 为空表示仍在暂停）
-- 复盘统计按此把暂停期内的日课从应练天数 / 计划组数分母中剔除，且暂停期无打卡不打断连续天数
CREATE TABLE IF NOT EXISTS t_relation_pause (
  pause_id      BIGINT    NOT NULL COMMENT '暂停区间标识',
  relation_id   BIGINT    NOT NULL COMMENT '所属关系 → DT-05',
  pause_start   DATETIME  NOT NULL COMMENT '暂停开始时间',
  pause_end     DATETIME  DEFAULT NULL COMMENT '恢复/解绑/管理员恢复服务时间；为空表示仍在暂停',
  operator_id   BIGINT    DEFAULT NULL COMMENT '触发暂停的操作人',
  created_at    DATETIME  NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at    DATETIME  NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (pause_id),
  KEY idx_pause_relation (relation_id, pause_start)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='附属：关系暂停区间｜写入模块 M-03｜复盘统计豁免依据';

CREATE TABLE IF NOT EXISTS t_data_grant (
  grant_id            BIGINT       NOT NULL COMMENT '授权记录标识',
  relation_id         BIGINT       NOT NULL COMMENT '所属关系 → DT-05',
  grant_type          VARCHAR(30)  NOT NULL COMMENT 'PROFILE_BODY 画像体测 / PLAN_SCHEDULE 计划日课 / CHECKIN_DETAIL 打卡明细 / BODY_REPORT 身体指标报告',
  is_granted          TINYINT      NOT NULL DEFAULT 0 COMMENT '是否开启，默认关闭；无一键全选同意',
  consent_text_ver    VARCHAR(20)  NOT NULL COMMENT '同意文本版本',
  granted_at          DATETIME     DEFAULT NULL,
  valid_until         DATETIME     NOT NULL COMMENT '授权到期时间，默认不超过 90 天',
  consent_digest      VARCHAR(64)  NOT NULL COMMENT '同意文本不可逆摘要',
  revoked_at          DATETIME     DEFAULT NULL,
  operator_id         BIGINT       NOT NULL COMMENT '操作人，必须为学员本人',
  created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (grant_id),
  -- IDX-03 授权校验：四类授权项不重复，C2 判定依据
  UNIQUE KEY uq_grant_type (relation_id, grant_type),
  KEY idx_grant_valid (relation_id, is_granted, valid_until)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='DT-06 数据授权项（每条关系 4 行，默认全关）｜写入模块 M-03｜API-09/10/11';

CREATE TABLE IF NOT EXISTS t_training_plan (
  plan_id          BIGINT       NOT NULL COMMENT '计划版本标识',
  relation_id      BIGINT       NOT NULL COMMENT '所属关系 → DT-05',
  version_no       INT          NOT NULL COMMENT '版本号，同关系内递增；已派发只读，调整生成新版本',
  total_weeks      INT          NOT NULL COMMENT '训练周期 1-52',
  split_pattern    VARCHAR(30)  NOT NULL COMMENT '分化方式',
  weekly_days      TINYINT      NOT NULL COMMENT '每周训练日 1-7',
  start_date       DATE         DEFAULT NULL COMMENT '开局日期：第 1 周该日期之前的星期几固定不可排课',
  status           VARCHAR(20)  NOT NULL COMMENT 'DRAFT 草稿 / DISPATCHED 已派发 / ARCHIVED 已归档',
  change_summary   VARCHAR(255) DEFAULT NULL,
  received_at      DATETIME     DEFAULT NULL COMMENT '学员确认接收时间；未确认前日课不可打卡',
  created_by       BIGINT       NOT NULL COMMENT '编制教练（教练主导计划，学员仅可申请调整）',
  created_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (plan_id),
  UNIQUE KEY uq_plan_version (relation_id, version_no),
  KEY idx_plan_relation (relation_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='DT-07 训练计划与不可变版本快照｜写入模块 M-04｜API-13/14/15';

-- ---------------------------------------------------------------------
-- 段 5/5：日课、动作、会话、组次、快照、反馈、审计（DT-08~14）
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS t_daily_schedule (
  schedule_id      BIGINT      NOT NULL COMMENT '日课标识',
  plan_id          BIGINT      NOT NULL COMMENT '所属计划版本 → DT-07',
  train_date       DATE        NOT NULL COMMENT '归属训练日',
  week_no          INT         NOT NULL,
  day_no           INT         NOT NULL,
  reminder_at      TIME        DEFAULT NULL,
  postpone_cnt     INT         NOT NULL DEFAULT 0 COMMENT '顺延次数 0-4',
  schedule_status  VARCHAR(20) NOT NULL COMMENT 'PENDING 待确认 / CONFIRMED 已确认 / DONE 已完成 / MISSED 已缺卡 / POSTPONED 已顺延',
  created_at       DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at       DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (schedule_id),
  KEY idx_schedule_date (plan_id, train_date),
  KEY idx_schedule_status (schedule_status, train_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='DT-08 按日展开的日课｜写入模块 M-04｜API-16/17';

CREATE TABLE IF NOT EXISTS t_plan_exercise (
  item_id                BIGINT      NOT NULL COMMENT '明细标识',
  schedule_id            BIGINT      NOT NULL COMMENT '所属日课 → DT-08',
  exercise_name          VARCHAR(60) NOT NULL COMMENT '动作名称（动作库字典）',
  muscle_group           VARCHAR(30) NOT NULL,
  sets                   TINYINT     NOT NULL COMMENT '目标组数 1-10',
  reps                   TINYINT     NOT NULL COMMENT '目标次数 1-30',
  intensity_pct          TINYINT     NOT NULL COMMENT '强度百分比 30-100',
  rest_sec               SMALLINT    NOT NULL COMMENT '组间歇息 30-300 s',
  warmup                 VARCHAR(200) DEFAULT NULL COMMENT '热身建议，执行前提示',
  substitute             VARCHAR(200) DEFAULT NULL COMMENT '低暴露替代动作，无法完成或不适时采用',
  stop_condition         VARCHAR(200) DEFAULT NULL COMMENT '停止条件，如尖锐痛/眩晕立即停止',
  expected_duration_sec  INT          DEFAULT NULL COMMENT '预计完成时长（秒），仅用于安排时间',
  rpe_target             DECIMAL(3,1) DEFAULT NULL COMMENT '目标自觉强度 RPE 1-10，可与打卡实测对照',
  contraindication_flag  TINYINT     NOT NULL DEFAULT 0 COMMENT '是否命中健康禁忌提示（仅提示，不构成诊断结论）',
  created_at             DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at             DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (item_id),
  KEY idx_exercise_schedule (schedule_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='DT-09 计划动作明细｜写入模块 M-04｜API-13/14/16';

CREATE TABLE IF NOT EXISTS t_training_session (
  session_id        BIGINT        NOT NULL COMMENT '会话标识',
  schedule_id       BIGINT        NOT NULL COMMENT '所属日课 → DT-08，同一日课仅一条生效会话',
  student_id        BIGINT        NOT NULL COMMENT '学员 → DT-01',
  plan_version_no   INT           NOT NULL COMMENT '执行时的计划版本号',
  start_time        DATETIME      NOT NULL,
  end_time          DATETIME      DEFAULT NULL,
  total_volume_kg   DECIMAL(10,1) NOT NULL DEFAULT 0 COMMENT '训练容量 Σ(重量×次数)',
  duration_min      INT           DEFAULT NULL COMMENT '本次训练总时长（分钟，学员实测；NULL=未记录）',
  session_status    VARCHAR(20)   NOT NULL COMMENT 'IN_PROGRESS 进行中 / DONE 已完成 / ABANDONED 已放弃',
  abandon_reason    VARCHAR(100)  DEFAULT NULL,
  version           INT           NOT NULL DEFAULT 0 COMMENT '乐观锁版本号：提交/撤回/删除会话时按版本条件更新，防并发覆盖',
  created_at        DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at        DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (session_id),
  UNIQUE KEY uq_session_schedule (schedule_id),
  KEY idx_session_student (student_id, start_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='DT-10 训练会话｜写入模块 M-05｜API-18/20';

CREATE TABLE IF NOT EXISTS t_set_record (
  record_id         BIGINT       NOT NULL COMMENT '组次标识',
  session_id        BIGINT       NOT NULL COMMENT '所属会话 → DT-10',
  student_id        BIGINT       NOT NULL COMMENT '学员冗余字段（由 M-05 单模块维护），支撑 IDX-02 组次查询',
  plan_exercise_id  BIGINT       DEFAULT NULL COMMENT '所属计划动作 → t_plan_exercise.item_id；旧数据为空',
  set_no            TINYINT      NOT NULL COMMENT '组序号，同一动作内唯一',
  weight_kg         DECIMAL(6,1) NOT NULL COMMENT '重量 >0，入参校验 0-500',
  reps              TINYINT      NOT NULL COMMENT '次数 1-100',
  rpe               DECIMAL(3,1) NOT NULL COMMENT '主观用力程度 0.0-10.0',
  rest_actual_sec   INT          DEFAULT NULL COMMENT '该组后实测组间歇（秒，0-1800；NULL=未记录）',
  duration_sec      INT          DEFAULT NULL COMMENT '计时动作本组实际用时（秒，0-3600；NULL=按次数记录）',
  actual_exercise   VARCHAR(60)  DEFAULT NULL COMMENT '本次实际做的动作（替换/降级时填写，空=按计划动作）',
  photo_key         VARCHAR(2000) DEFAULT NULL COMMENT '对象存储键，可多个用英文逗号分隔（最多 9 个），私有读；禁止存公开链接',
  photo_pending     TINYINT      NOT NULL DEFAULT 0 COMMENT '照片待补传（24 h），文字打卡先落库',
  occurred_at       DATETIME     NOT NULL COMMENT '原始发生时间，用于补交归属',
  idempotency_key   VARCHAR(64)  NOT NULL COMMENT '幂等键，防重复计数（FT-10）',
  correction_of     BIGINT       DEFAULT NULL COMMENT '指向被更正的原记录',
  created_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (record_id),
  -- IDX-05 幂等
  UNIQUE KEY uq_set_idempotency (idempotency_key),
  -- IDX-02 组次查询：一个动作的多组可以重号，彼此互不冲突
  UNIQUE KEY uq_set_no (session_id, plan_exercise_id, set_no),
  KEY idx_set_exercise (session_id, plan_exercise_id),
  KEY idx_set_student_time (student_id, occurred_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='DT-11 逐组重量/次数/RPE 与照片｜写入模块 M-05｜API-18/19/21';

CREATE TABLE IF NOT EXISTS t_checkin_summary (
  summary_id          BIGINT        NOT NULL COMMENT '快照标识',
  student_id          BIGINT        NOT NULL COMMENT '学员 → DT-01',
  stat_date           DATE          NOT NULL COMMENT '归属日',
  planned_sets        INT           NOT NULL,
  done_sets           INT           NOT NULL,
  execution_rate      DECIMAL(5,1)  NOT NULL COMMENT '执行率 0-100，保留一位小数',
  volume_kg           DECIMAL(10,1) NOT NULL DEFAULT 0,
  streak_days         INT           NOT NULL DEFAULT 0,
  synced_to_coach_at  DATETIME      DEFAULT NULL COMMENT '教练端同步时间（≤5 s）',
  created_at          DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at          DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (summary_id),
  UNIQUE KEY uq_summary_day (student_id, stat_date),
  KEY idx_summary_sync (student_id, synced_to_coach_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='DT-12 打卡汇总快照（只读快照，教练端与报表消费）｜写入模块 M-05｜API-20/21/26';

CREATE TABLE IF NOT EXISTS t_feedback (
  feedback_id    BIGINT        NOT NULL COMMENT '记录标识',
  relation_id    BIGINT        NOT NULL COMMENT '所属关系 → DT-05',
  sender_role    VARCHAR(20)   NOT NULL COMMENT 'STUDENT 学员 / COACH 教练',
  ref_type       VARCHAR(20)   NOT NULL COMMENT 'SESSION 会话 / SET 组次 / PLAN 计划 / REPORT 报告',
  ref_id         BIGINT        NOT NULL,
  msg_type       VARCHAR(20)   NOT NULL COMMENT 'COMMENT 点评 / URGE 督促 / QUESTION 提问 / REPLY 回复',
  content        VARCHAR(1000) NOT NULL COMMENT '内容，不含个人敏感明细',
  created_at     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (feedback_id),
  KEY idx_feedback_relation (relation_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='DT-13 点评、督促、提问与回复｜写入模块 M-06｜API-23/24/25';

-- DT-15 阶段报告批注与主观反馈：一条报告下可多条，展示取最新，不覆盖历史
CREATE TABLE IF NOT EXISTS t_report_feedback (
  feedback_id   BIGINT       NOT NULL COMMENT '记录标识',
  relation_id   BIGINT       NOT NULL COMMENT '所属关系 → DT-05',
  cycle_id      BIGINT       NOT NULL COMMENT '报告／周期标识，与 API-26 的 cycleId 同源',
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

CREATE TABLE IF NOT EXISTS t_audit_log (
  log_id          BIGINT       NOT NULL COMMENT '日志标识',
  operator_id     BIGINT       NOT NULL,
  operator_role   VARCHAR(20)  NOT NULL,
  action_type     VARCHAR(30)  NOT NULL COMMENT 'GRANT_OPEN / GRANT_REVOKE / STATUS_CHANGE / DATA_VIEW / ACCESS_DENIED',
  target_type     VARCHAR(30)  NOT NULL,
  target_id       BIGINT       NOT NULL COMMENT '目标标识，仅记录元数据',
  before_value    VARCHAR(100) DEFAULT NULL COMMENT '变更前值，脱敏',
  after_value     VARCHAR(100) DEFAULT NULL COMMENT '变更后值，脱敏',
  trace_id        VARCHAR(64)  NOT NULL COMMENT '请求链路标识',
  created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (log_id),
  -- IDX-04 审计检索
  KEY idx_audit_operator (operator_id, created_at),
  KEY idx_audit_action (action_type, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='DT-14 授权、关系、查看与越权留痕（独立事务，业务回滚不撤销留痕）｜写入模块 M-09｜API-30';

-- =====================================================================
-- IDX-01～08 索引与数据一致性约束汇总
-- IDX-01 关系唯一性  : uq_relation_active_student（学员最多一条服务中/复盘关系）/ uq_relation_active_pair（1 对 1 不重复）；教练 20 人上限由 C3 保证
-- IDX-02 组次查询    : idx_set_student_time(student_id, occurred_at) / uq_set_no(session_id, set_no)
-- IDX-03 授权校验    : uq_grant_type(relation_id, grant_type)
-- IDX-04 审计检索    : idx_audit_operator / idx_audit_action
-- IDX-05 幂等        : uq_set_idempotency(idempotency_key) + Redis fitgo:idem:{key} 双重拦截
-- IDX-06 一致性      : DT-05 与 DT-06 状态变更必须在同一事务完成（RelationCommandService，禁止中间态）
-- IDX-07 脱敏        : 审计日志与运营后台查询结果一律脱敏，禁止返回体测数值与打卡明细（IDX-07 / NFR-P）
-- IDX-08 留存        : 业务数据留存至学员注销；运行日志≥180 天；授权变更审计≥3 年；均不可编辑删除
-- 并发更新以时间戳最早一次为准，其余返回 40905 状态冲突（乐观锁）
-- =====================================================================

-- ---------------------------------------------------------------------
-- 附属表：调休申请（学员申请 → 教练审批 → M-04 改日课 train_date）
-- 不改计划版本快照，只改日课实际执行日期；统计按 train_date 聚合自动生效
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS t_schedule_adjust (
  adjust_id      BIGINT       NOT NULL COMMENT '调休申请标识',
  relation_id    BIGINT       NOT NULL COMMENT '指导关系 → DT-03',
  student_id     BIGINT       NOT NULL COMMENT '申请学员',
  coach_id       BIGINT       NOT NULL COMMENT '审批教练',
  from_date      DATE         NOT NULL COMMENT '原训练日（想调走的日期）',
  to_date        DATE         NOT NULL COMMENT '目标训练日（想调到哪天）',
  reason         VARCHAR(200) DEFAULT NULL COMMENT '调休原因',
  status         VARCHAR(20)  NOT NULL COMMENT 'PENDING 待审批 / APPROVED 已通过 / REJECTED 已拒绝 / CANCELLED 已撤回',
  reject_reason  VARCHAR(200) DEFAULT NULL COMMENT '拒绝原因',
  created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  handled_at     DATETIME     DEFAULT NULL COMMENT '审批／撤回时间',
  PRIMARY KEY (adjust_id),
  KEY idx_adjust_student (student_id, status),
  KEY idx_adjust_coach (coach_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='附属：训练日调休申请｜写入模块 M-04｜/schedules/adjust';

-- ---------------------------------------------------------------------
-- 附属表：动作字典（原 DictService 里的 12 个名称常量升级为可维护字典）
-- muscle_group 统一用报表口径的 6 大肌群：胸/背/腿/肩/臂/核心，
-- 这样按动作统计与按肌群周组数统计用的是同一套归属，不再出现「三头」「腿/臀」各写各的。
-- source=BUILTIN 为系统内置（全教练可见），COACH 为教练自建（仅本人可见）。
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS t_exercise (
  exercise_id          BIGINT       NOT NULL COMMENT '动作标识',
  name                 VARCHAR(60)  NOT NULL COMMENT '动作名称，同一创建人下不重复',
  muscle_group         VARCHAR(30)  NOT NULL COMMENT '主肌群：胸/背/腿/肩/臂/核心',
  equipment            VARCHAR(40)  DEFAULT NULL COMMENT '器械：杠铃/哑铃/绳索/器械/自重/壶铃',
  default_sets         TINYINT      NOT NULL DEFAULT 3 COMMENT '默认组数 1-10',
  default_reps         TINYINT      NOT NULL DEFAULT 10 COMMENT '默认次数 1-30',
  default_intensity_pct TINYINT     NOT NULL DEFAULT 65 COMMENT '默认强度 %1RM 30-100',
  default_rest_sec     SMALLINT     NOT NULL DEFAULT 90 COMMENT '默认组间歇 30-300 秒',
  default_rpe          DECIMAL(3,1) DEFAULT NULL COMMENT '默认目标 RPE 1-10',
  warmup               VARCHAR(200) DEFAULT NULL COMMENT '默认热身建议',
  substitute           VARCHAR(200) DEFAULT NULL COMMENT '默认替代动作',
  stop_condition       VARCHAR(200) DEFAULT NULL COMMENT '默认停止条件',
  source               VARCHAR(10)  NOT NULL DEFAULT 'BUILTIN' COMMENT 'BUILTIN 内置 / COACH 教练自建',
  owner_coach_id       BIGINT       DEFAULT NULL COMMENT 'COACH 自建时的创建教练',
  enabled              TINYINT      NOT NULL DEFAULT 1 COMMENT '1 启用 / 0 停用（停用不下发编辑器）',
  created_at           DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at           DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (exercise_id),
  KEY idx_exercise_dict_name (name),
  KEY idx_exercise_dict_group (muscle_group, enabled),
  KEY idx_exercise_dict_owner (owner_coach_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='附属：动作字典（含默认训练参数）｜写入模块 M-04｜/exercises';

-- ---------------------------------------------------------------------
-- 附属表：周期复盘结论 / 学员评价（按关系 + 周期号存档，续约不覆盖上一周期）
-- 原实现写 Redis 且结论键不含周期号：续约后重写会覆盖上一期，365 天过期即丢。
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS t_review_conclusion (
  conclusion_id   BIGINT        NOT NULL COMMENT '结论标识',
  relation_id     BIGINT        NOT NULL COMMENT '所属关系 → DT-05',
  cycle_no        INT           NOT NULL DEFAULT 1 COMMENT '第几训练周期',
  coach_id        BIGINT        NOT NULL COMMENT '提交教练',
  content         VARCHAR(2000) NOT NULL COMMENT '复盘结论',
  created_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (conclusion_id),
  UNIQUE KEY uq_review_cycle (relation_id, cycle_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='附属：周期复盘结论｜写入模块 M-07｜/reviews/{cycleId}';

CREATE TABLE IF NOT EXISTS t_evaluation (
  evaluation_id   BIGINT        NOT NULL COMMENT '评价标识',
  relation_id     BIGINT        NOT NULL COMMENT '所属关系 → DT-05',
  cycle_no        INT           NOT NULL DEFAULT 1 COMMENT '第几训练周期',
  student_id      BIGINT        NOT NULL COMMENT '评价学员',
  coach_id        BIGINT        NOT NULL COMMENT '被评价教练',
  score           TINYINT       NOT NULL COMMENT '评分 1-5',
  content         VARCHAR(1000) DEFAULT NULL COMMENT '文字评价',
  created_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (evaluation_id),
  UNIQUE KEY uq_eval_cycle (relation_id, cycle_no),
  KEY idx_eval_coach (coach_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='附属：学员评价教练（按周期存档）｜写入模块 M-07｜/evaluations';

-- ---------------------------------------------------------------------
-- 附属表：站内消息（原实现只在 Redis 列表保存 30 天 / 100 条，重启或过期即丢）
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS t_notification (
  notification_id BIGINT        NOT NULL COMMENT '消息标识',
  user_id         BIGINT        NOT NULL COMMENT '接收人（学员/教练/管理员账号 ID）',
  event_type      VARCHAR(30)   NOT NULL COMMENT '事件码，如 PLAN_DISPATCH / CHECKIN / ANNOUNCEMENT',
  content         VARCHAR(500)  NOT NULL COMMENT '消息正文',
  read_at         DATETIME      DEFAULT NULL COMMENT '已读时间，空=未读',
  created_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (notification_id),
  KEY idx_notification_user (user_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='附属：站内消息（持久化）｜写入模块 M-09｜/notify';
