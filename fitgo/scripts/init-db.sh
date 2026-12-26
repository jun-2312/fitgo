#!/usr/bin/env bash
# 手动重建/初始化数据库（首次启动已由 MySQL initdb 自动执行）
# 用法：./scripts/init-db.sh [--force]
set -euo pipefail
cd "$(dirname "$0")/.."
DB_NAME=${DB_NAME:-fitgo}
DB_USER=${DB_USER:-fitgo}
DB_PASSWORD=${DB_PASSWORD:-change_me}
ROOT_PW=${DB_ROOT_PASSWORD:-change_me_root}

exec_sql() {
  docker compose exec -T mysql mysql -u root -p"$ROOT_PW" "$DB_NAME" < "$1"
}
echo "== 1/2 schema.sql（DT-01～14 + IDX-01～08）=="
exec_sql scripts/db/schema.sql
echo "== 2/2 init_data.sql =="
exec_sql scripts/db/init_data.sql
echo "完成：14 张表已建立，初始化数据已载入。"
