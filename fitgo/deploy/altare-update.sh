#!/usr/bin/env bash
# 健行 FitGo · Altare 沙盒增量更新（由 GitHub Actions 或手工调用）
# 依赖首次 altare-bootstrap.sh 生成的 /opt/fitgo-data/fitgo.env
set -euo pipefail

DATA_DIR="${DATA_DIR:-/opt/fitgo-data}"
APP_DIR="${APP_DIR:-/opt/fitgo}"
FITGO="$APP_DIR/fitgo"
ENV_FILE="$DATA_DIR/fitgo.env"
[ -f "$ENV_FILE" ] || { echo "缺少 $ENV_FILE，请先执行 altare-bootstrap.sh"; exit 1; }
set -a; . "$ENV_FILE"; set +a

echo "==> 拉取 GitHub 最新代码"
git -C "$APP_DIR" pull --ff-only

echo "==> 确认 MySQL / Redis 在线"
if ! mysqladmin ping -h 127.0.0.1 -u"$DB_USER" -p"$DB_PASSWORD" --silent 2>/dev/null; then
  mysqld --user=mysql --datadir="$DATA_DIR/mysql" \
    --socket=/var/run/mysqld/mysqld.sock --pid-file=/var/run/mysqld/mysqld.pid \
    --port=3306 --bind-address=127.0.0.1 \
    --character-set-server=utf8mb4 --collation-server=utf8mb4_unicode_ci \
    --default-time-zone=+08:00 --innodb-buffer-pool-size=256M --skip-log-bin \
    --daemonize
fi
if ! redis-cli ping >/dev/null 2>&1; then
  redis-server --daemonize yes --bind 127.0.0.1 --port 6379 \
    --maxmemory 64mb --maxmemory-policy allkeys-lru \
    --dir "$DATA_DIR/redis" --appendonly yes
fi

echo "==> 构建前端与后端"
cd "$FITGO/fitgo-frontend" && npm ci && npm run build
cd "$FITGO/fitgo-backend" && mvn -q -B -ntp -DskipTests package

echo "==> 重启后端"
pkill -f 'fitgo-backend-0.1.0-SNAPSHOT.jar' 2>/dev/null || true
sleep 1
nohup java -Xms256m -Xmx1200m -Dfile.encoding=UTF-8 \
  -jar "$FITGO/fitgo-backend/target/fitgo-backend-0.1.0-SNAPSHOT.jar" \
  --spring.profiles.active=dev --server.port=18080 > "$DATA_DIR/logs/backend.log" 2>&1 &
nginx -s reload 2>/dev/null || true

for i in $(seq 1 60); do
  if curl -sf http://127.0.0.1:18080/api/v1/health | grep -q '20000'; then
    echo "==> 更新完成，健康检查通过"; exit 0
  fi
  sleep 2
done
echo "后端未就绪，最后 80 行日志："; tail -80 "$DATA_DIR/logs/backend.log"; exit 1
