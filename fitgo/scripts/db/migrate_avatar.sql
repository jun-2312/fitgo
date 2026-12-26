-- 第 8 轮追加：学员 / 教练头像字段（对象 key 私有读，带时效签名访问）
ALTER TABLE t_student
  ADD COLUMN avatar_key VARCHAR(160) DEFAULT NULL COMMENT '头像对象 key（私有读，带时效签名访问）' AFTER birth_date;
ALTER TABLE t_coach
  ADD COLUMN avatar_key VARCHAR(160) DEFAULT NULL COMMENT '头像对象 key（私有读，带时效签名访问）' AFTER intro;
