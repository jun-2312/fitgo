-- P0 并发保护与暂停期统计口径迁移（幂等：已存在则跳过对应语句）
SET NAMES utf8mb4;

-- 1) 关系暂停区间表：暂停写入 start，恢复/解绑/管理员恢复写入 end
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

-- 2) 训练会话乐观锁版本号（提交 / 撤回 / 删除会话按版本条件更新）
--    执行前可用 SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA='fitgo'
--    AND TABLE_NAME='t_training_session' AND COLUMN_NAME='version' 判断是否已加列
ALTER TABLE t_training_session
  ADD COLUMN version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号' AFTER abandon_reason;

-- 3) 历史数据补齐：当前仍处于 RS_05 的关系补一条「仍在暂停中」的区间（pause_start 取最近更新时间近似）
INSERT INTO t_relation_pause (pause_id, relation_id, pause_start, pause_end, operator_id)
SELECT r.relation_id, r.relation_id, r.updated_at, NULL, NULL
FROM t_guidance_relation r
WHERE r.relation_status = 'RS_05'
  AND NOT EXISTS (SELECT 1 FROM t_relation_pause p WHERE p.relation_id = r.relation_id AND p.pause_end IS NULL);
