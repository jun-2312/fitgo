#!/usr/bin/env bash
# FitGo 沙盒重启后一键恢复：MySQL / Redis / Nginx / 后端(prod) / 公网隧道
set -uo pipefail
DATA_DIR="${DATA_DIR:-/opt/fitgo-data}"
APP_DIR="${APP_DIR:-/opt/fitgo}"
FITGO="$APP_DIR/fitgo"
ENV_FILE="$DATA_DIR/fitgo.env"
[ -f "$ENV_FILE" ] || { echo "缺少 $ENV_FILE"; exit 1; }
set -a; . "$ENV_FILE"; set +a
mkdir -p "$DATA_DIR/logs" "$DATA_DIR/redis" /var/run/mysqld

if ! mysqladmin ping -h 127.0.0.1 -u"$DB_USER" -p"$DB_PASSWORD" --silent 2>/dev/null; then
  echo "==> 启动 MySQL"
  mysqld --user=mysql --datadir="$DATA_DIR/mysql" \
    --socket=/var/run/mysqld/mysqld.sock --pid-file=/var/run/mysqld/mysqld.pid \
    --port=3306 --bind-address=127.0.0.1 \
    --character-set-server=utf8mb4 --collation-server=utf8mb4_unicode_ci \
    --default-time-zone=+08:00 --innodb-buffer-pool-size=256M --skip-log-bin \
    --daemonize
  for i in $(seq 1 24); do
    mysqladmin ping -h 127.0.0.1 -u"$DB_USER" -p"$DB_PASSWORD" --silent 2>/dev/null && break
    sleep 1
  done
fi

if ! redis-cli ping >/dev/null 2>&1; then
  echo "==> 启动 Redis"
  redis-server --daemonize yes --bind 127.0.0.1 --port 6379 \
    --maxmemory 64mb --maxmemory-policy allkeys-lru \
    --dir "$DATA_DIR/redis" --appendonly yes
fi

if ! pgrep -x nginx >/dev/null 2>&1; then
  echo "==> 启动 Nginx"
  nginx 2>/dev/null || true
else
  nginx -s reload 2>/dev/null || true
fi

if ! curl -sf http://127.0.0.1:18080/api/v1/health | grep -q 20000; then
  echo "==> 启动后端 (prod)"
  pkill -f 'fitgo-backend-0.1.0-SNAPSHOT.jar' 2>/dev/null || true
  sleep 1
  nohup java -Xms256m -Xmx1200m -Dfile.encoding=UTF-8 \
    -jar "$FITGO/fitgo-backend/target/fitgo-backend-0.1.0-SNAPSHOT.jar" \
    --spring.profiles.active="${SPRING_PROFILES_ACTIVE:-prod}" --server.port=18080 \
    > "$DATA_DIR/logs/backend.log" 2>&1 &
  for i in $(seq 1 45); do
    curl -sf http://127.0.0.1:18080/api/v1/health | grep -q 20000 && break
    sleep 2
  done
fi

echo -n "HEALTH: "; curl -s http://127.0.0.1:18080/api/v1/health | head -c 130; echo
echo -n "WEB: "; curl -s -o /dev/null -w "%{http_code}\n" http://127.0.0.1:8080/

CF_BIN="$(command -v cloudflared 2>/dev/null || true)"
[ -n "$CF_BIN" ] || CF_BIN=/usr/local/bin/cloudflared
if [ -x "$CF_BIN" ] && ! pgrep -f 'cloudflared tunnel' >/dev/null 2>&1; then
  echo "==> 启动公网隧道"
  nohup "$CF_BIN" tunnel --no-autoupdate --url http://127.0.0.1:8080 > "$DATA_DIR/logs/cf.log" 2>&1 &
  sleep 12
fi
URL="$(grep -oE 'https://[a-z0-9-]+\.trycloudflare\.com' "$DATA_DIR/logs/cf.log" 2>/dev/null | head -1)"
echo "PUBLIC_URL=${URL:-未获取到，请查看 $DATA_DIR/logs/cf.log}"
