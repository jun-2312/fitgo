#!/usr/bin/env bash
# 健行 FitGo · Altare 沙盒增量更新（由 GitHub Actions 或手工调用）
# 依赖首次 altare-bootstrap.sh 生成的 /opt/fitgo-data/fitgo.env
set -euo pipefail

DATA_DIR="${DATA_DIR:-/opt/fitgo-data}"
APP_DIR="${APP_DIR:-/opt/fitgo}"
FITGO="$APP_DIR/fitgo"
ENV_FILE="$DATA_DIR/fitgo.env"
[ -f "$ENV_FILE" ] || { echo "缺少 $ENV_FILE，请先执行 altare-bootstrap.sh"; exit 1; }
# 安全升级：旧版 dev+stub 配置自动切到 prod+console（验证码仅写后端日志，不回显）
sed -i -E 's/^SPRING_PROFILES_ACTIVE=.*/SPRING_PROFILES_ACTIVE=prod/; s/^SMS_CHANNEL=.*/SMS_CHANNEL=console/; s/^JWT_COOKIE_SECURE=.*/JWT_COOKIE_SECURE=true/; s/^SMS_DEV_CODE=.*/SMS_DEV_CODE=false/; s/^SPRINGDOC_ENABLED=.*/SPRINGDOC_ENABLED=false/' "$ENV_FILE"
grep -q '^SMS_DEV_CODE=' "$ENV_FILE" || echo 'SMS_DEV_CODE=false' >> "$ENV_FILE"
grep -q '^SPRINGDOC_ENABLED=' "$ENV_FILE" || echo 'SPRINGDOC_ENABLED=false' >> "$ENV_FILE"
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

echo "==> 管理员初始密码检查（公开默认哈希自动随机化）"
DEFAULT_ADMIN_HASH='$2a$10$ApGnyGjS9PL0bMFbUVdZpO2VY9swNbvJ8KZ7iH4Pg/c4P49qDxQW.'
ADMIN_PASSWORD_HASH="${ADMIN_PASSWORD_HASH#\'}"; ADMIN_PASSWORD_HASH="${ADMIN_PASSWORD_HASH%\'}"
# 生成 BCrypt 哈希：优先 htpasswd / python3-bcrypt，其次 jshell（含 $JAVA_HOME 绝对路径），最后 java 单文件模式。
gen_bcrypt() {
  local pw="$1" hash="" js="" java_bin=""
  if command -v htpasswd >/dev/null 2>&1; then
    hash="$(htpasswd -bnBC 10 '' "$pw" 2>/dev/null | tr -d '\r' | cut -d: -f2 || true)"
  fi
  if [ -z "$hash" ] && command -v python3 >/dev/null 2>&1; then
    hash="$(python3 -c 'import bcrypt,sys;print(bcrypt.hashpw(sys.argv[1].encode(),bcrypt.gensalt(rounds=10)).decode())' "$pw" 2>/dev/null || true)"
  fi
  if [ -z "$hash" ]; then
    js="$(command -v jshell 2>/dev/null || true)"
    if [ -z "$js" ] && [ -n "${JAVA_HOME:-}" ] && [ -x "$JAVA_HOME/bin/jshell" ]; then js="$JAVA_HOME/bin/jshell"; fi
    if [ -n "$js" ]; then
      hash="$("$js" --class-path "$CRYPTO_JAR:$JCL_JAR" -q 2>/dev/null <<EOF | sed -n 's/^HASH://p'
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
System.out.println("HASH:" + new BCryptPasswordEncoder().encode("${pw}"));
/exit
EOF
)"
    fi
  fi
  if [ -z "$hash" ]; then
    java_bin="$(command -v java 2>/dev/null || true)"
    if [ -z "$java_bin" ] && [ -n "${JAVA_HOME:-}" ] && [ -x "$JAVA_HOME/bin/java" ]; then java_bin="$JAVA_HOME/bin/java"; fi
    if [ -n "$java_bin" ]; then
      printf 'import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;\npublic class BcHash { public static void main(String[] a){ System.out.println(new BCryptPasswordEncoder().encode(a[0])); } }\n' > /tmp/BcHash.java
      hash="$("$java_bin" -cp "$CRYPTO_JAR:$JCL_JAR" /tmp/BcHash.java "$pw" 2>/dev/null || true)"
    fi
  fi
  printf '%s' "$hash" | tr -d '\r' | grep -oE '\$2[aby]\$[0-9]{2}\$[./A-Za-z0-9]{53}' | head -1
}
if [ -z "${ADMIN_PASSWORD_HASH:-}" ] || [ "$ADMIN_PASSWORD_HASH" = "$DEFAULT_ADMIN_HASH" ]; then
  ADMIN_PASSWORD="$(openssl rand -hex 12)"
  CRYPTO_JAR="$(find /root/.m2/repository/org/springframework/security/spring-security-crypto -name 'spring-security-crypto-*.jar' | sort -V | tail -1)"
  JCL_JAR="$(find /root/.m2/repository/org/springframework/spring-jcl -name 'spring-jcl-*.jar' | sort -V | tail -1)"
  ADMIN_PASSWORD_HASH="$(gen_bcrypt "$ADMIN_PASSWORD")"
  if [ -z "$ADMIN_PASSWORD_HASH" ]; then
    echo "管理员密码哈希生成失败：请先在本机生成 BCrypt 哈希，export ADMIN_PASSWORD_HASH='\$2a\$10\$...' 后重跑本脚本"
    exit 1
  fi
  sed -i -E "s|^ADMIN_PASSWORD_HASH=.*|ADMIN_PASSWORD_HASH='${ADMIN_PASSWORD_HASH}'|" "$ENV_FILE"
  printf '%s\n' "$ADMIN_PASSWORD" > "$DATA_DIR/admin-initial-password.txt"
  chmod 600 "$DATA_DIR/admin-initial-password.txt"
  echo "    新管理员账号：${ADMIN_PHONE:-13900000000}  初始密码：${ADMIN_PASSWORD}（已存 $DATA_DIR/admin-initial-password.txt）"
fi
set -a; . "$ENV_FILE"; set +a

echo "==> 重启后端"
pkill -f 'fitgo-backend-0.1.0-SNAPSHOT.jar' 2>/dev/null || true
sleep 1
nohup java -Xms256m -Xmx1200m -Dfile.encoding=UTF-8 \
  -jar "$FITGO/fitgo-backend/target/fitgo-backend-0.1.0-SNAPSHOT.jar" \
  --spring.profiles.active="${SPRING_PROFILES_ACTIVE:-prod}" --server.port=18080 > "$DATA_DIR/logs/backend.log" 2>&1 &
nginx -s reload 2>/dev/null || true

for i in $(seq 1 60); do
  if curl -sf http://127.0.0.1:18080/api/v1/health | grep -q '20000'; then
    echo "==> 更新完成，健康检查通过"; exit 0
  fi
  sleep 2
done
echo "后端未就绪，最后 80 行日志："; tail -80 "$DATA_DIR/logs/backend.log"; exit 1
