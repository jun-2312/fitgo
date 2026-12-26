-- 打卡照片/视频由单张扩展为多张（最多 9 个，多个 key 以英文逗号分隔存同一字段）
-- 执行：mysql -h127.0.0.1 -ufitgo -pchange_me fitgo < scripts/db/migrate_multi_media.sql
ALTER TABLE t_set_record
  MODIFY COLUMN photo_key VARCHAR(2000) DEFAULT NULL
  COMMENT '对象存储键，可多个用英文逗号分隔（最多 9 个），私有读；禁止存公开链接';
