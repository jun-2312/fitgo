#!/usr/bin/env bash
# 健行 FitGo · Altare 沙盒首次部署脚本（Debian/Ubuntu，root，无 Docker / 无 systemd）
# 用法：
#   REPO_URL=https://github.com/<用户>/<仓库>.git ALTARE_WEB_PORT=8080 bash deploy/altare-bootstrap.sh
# 可选环境变量：APP_DIR(默认 /opt/fitgo)、DATA_DIR(默认 /opt/fitgo-data)、
#   DB_PASSWORD、JWT_SECRET、AES_KEY、ADMIN_PHONE(默认 13900000000)、ADMIN_PASSWORD_HASH
set -euo pipefail

: "${REPO_URL:?请设置 REPO_URL 为你的 GitHub 仓库 HTTPS 地址}"
: "${ALTARE_WEB_PORT:?请在 Altare Console → Network 添加 Web 端口后传入 ALTARE_WEB_PORT}"

APP_DIR="${APP_DIR:-/opt/fitgo}"
DATA_DIR="${DATA_DIR:-/opt/fitgo-data}"
ADMIN_PHONE="${ADMIN_PHONE:-13900000000}"
export DEBIAN_FRONTEND=noninteractive

echo "==> [1/7] 安装 JDK 17 / Maven / Node 20 / Nginx / MySQL 8 / Redis"
apt-get update -qq
apt-get install -y -qq curl ca-certificates gnupg git openssl nginx redis-server \
  openjdk-17-jdk-headless maven mysql-server-8.0
if ! node -v 2>/dev/null | grep -q '^v20'; then
  curl -fsSL https://deb.nodesource.com/setup_20.x | bash - >/dev/null
  apt-get install -y -qq nodejs
fi

echo "==> [2/7] 获取源码"
mkdir -p "$DATA_DIR/mysql" "$DATA_DIR/redis" "$DATA_DIR/logs" /var/run/mysqld
chown -R mysql:mysql "$DATA_DIR/mysql" /var/run/mysqld
if [ ! -d "$APP_DIR/.git" ]; then
  git clone --depth 1 "$REPO_URL" "$APP_DIR"
else
  git -C "$APP_DIR" pull --ff-only
fi
FITGO="$APP_DIR/fitgo"

echo "==> [3/7] 生成并保存运行密钥（仅首次；已存在的 env 自动升级为公网安全配置）"
ENV_FILE="$DATA_DIR/fitgo.env"
ADMIN_PWD_FILE="$DATA_DIR/admin-initial-password.txt"
if [ ! -f "$ENV_FILE" ]; then
  : "${DB_PASSWORD:=$(openssl rand -hex 12)}"
  : "${JWT_SECRET:=$(openssl rand -base64 32)}"
  : "${AES_KEY:=$(openssl rand -base64 32)}"
  cat > "$ENV_FILE" <<EOF
DB_HOST=127.0.0.1
DB_PORT=3306
DB_NAME=fitgo
DB_USER=fitgo
DB_PASSWORD=${DB_PASSWORD}
DB_ROOT_PASSWORD=${DB_PASSWORD}_root
REDIS_HOST=127.0.0.1
REDIS_PORT=6379
REDIS_PASSWORD=
SPRING_PROFILES_ACTIVE=prod
JWT_SECRET=${JWT_SECRET}
AES_KEY=${AES_KEY}
JWT_COOKIE_SECURE=true
SMS_CHANNEL=console
SMS_DEV_CODE=false
SPRINGDOC_ENABLED=false
ADMIN_PHONE=${ADMIN_PHONE}
ADMIN_PASSWORD_HASH='${ADMIN_PASSWORD_HASH:-}'
OSS_ENDPOINT=
OSS_UPLOAD_DIR=${DATA_DIR}/uploads
FITGO_WORKER_ID=1
TZ=Asia/Shanghai
EOF
  chmod 600 "$ENV_FILE"
  echo "    已生成 $ENV_FILE（DB_PASSWORD=$DB_PASSWORD）"
else
  # 旧版 dev+stub 配置平滑升级为公网安全配置（验证码只进服务端日志、关闭 Swagger、Secure Cookie）
  sed -i -E 's/^SPRING_PROFILES_ACTIVE=.*/SPRING_PROFILES_ACTIVE=prod/; s/^SMS_CHANNEL=.*/SMS_CHANNEL=console/; s/^JWT_COOKIE_SECURE=.*/JWT_COOKIE_SECURE=true/' "$ENV_FILE"
  grep -q '^SMS_DEV_CODE=' "$ENV_FILE" || echo 'SMS_DEV_CODE=false' >> "$ENV_FILE"
  grep -q '^SPRINGDOC_ENABLED=' "$ENV_FILE" || echo 'SPRINGDOC_ENABLED=false' >> "$ENV_FILE"
  sed -i -E 's/^SMS_DEV_CODE=.*/SMS_DEV_CODE=false/; s/^SPRINGDOC_ENABLED=.*/SPRINGDOC_ENABLED=false/' "$ENV_FILE"
  echo "    已将已有 $ENV_FILE 升级为 prod + console（安全）配置"
fi
set -a; . "$ENV_FILE"; set +a
mkdir -p "$OSS_UPLOAD_DIR"

echo "==> [4/7] 启动本地 MySQL 8（无 systemd，直接 daemon）"
if [ ! -f "$DATA_DIR/mysql/ibdata1" ]; then
  mysqld --initialize-insecure --user=mysql --datadir="$DATA_DIR/mysql"
fi
if ! mysqladmin ping -h 127.0.0.1 -uroot --silent 2>/dev/null; then
  mysqld --user=mysql --datadir="$DATA_DIR/mysql" \
    --socket=/var/run/mysqld/mysqld.sock --pid-file=/var/run/mysqld/mysqld.pid \
    --port=3306 --bind-address=127.0.0.1 \
    --character-set-server=utf8mb4 --collation-server=utf8mb4_unicode_ci \
    --default-time-zone=+08:00 --innodb-buffer-pool-size=256M --skip-log-bin \
    --daemonize
fi
for i in $(seq 1 30); do mysqladmin ping -h 127.0.0.1 -uroot --silent && break; sleep 1; done
mysql -uroot -S /var/run/mysqld/mysqld.sock <<SQL
CREATE DATABASE IF NOT EXISTS fitgo CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER IF NOT EXISTS 'fitgo'@'127.0.0.1' IDENTIFIED BY '${DB_PASSWORD}';
GRANT ALL PRIVILEGES ON fitgo.* TO 'fitgo'@'127.0.0.1';
FLUSH PRIVILEGES;
SQL
# 首次建库：schema.sql + init_data.sql；应用启动时 SchemaMigrationRunner 自动补 V3/V6 到 24 表
if [ "$(mysql -N -uroot -S /var/run/mysqld/mysqld.sock -D fitgo -e "SHOW TABLES" | wc -l)" -eq 0 ]; then
  mysql -uroot -S /var/run/mysqld/mysqld.sock -D fitgo < "$FITGO/scripts/db/schema.sql"
  mysql -uroot -S /var/run/mysqld/mysqld.sock -D fitgo < "$FITGO/scripts/db/init_data.sql"
fi

echo "==> [5/7] 启动本地 Redis（64MB 上限）"
if ! redis-cli ping >/dev/null 2>&1; then
  redis-server --daemonize yes --bind 127.0.0.1 --port 6379 \
    --maxmemory 64mb --maxmemory-policy allkeys-lru \
    --dir "$DATA_DIR/redis" --appendonly yes
fi

echo "==> [6/7] 构建前端与后端"
cd "$FITGO/fitgo-frontend" && npm ci && npm run build
cd "$FITGO/fitgo-backend" && mvn -q -B -ntp -DskipTests package

echo "==> [6.5/7] 管理员初始密码（首次或仍为公开默认哈希时随机生成）"
DEFAULT_ADMIN_HASH='$2a$10$ApGnyGjS9PL0bMFbUVdZpO2VY9swNbvJ8KZ7iH4Pg/c4P49qDxQW.'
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
ADMIN_PASSWORD_HASH="${ADMIN_PASSWORD_HASH#\'}"; ADMIN_PASSWORD_HASH="${ADMIN_PASSWORD_HASH%\'}"
if [ -z "${ADMIN_PASSWORD_HASH:-}" ] || [ "$ADMIN_PASSWORD_HASH" = "$DEFAULT_ADMIN_HASH" ]; then
  ADMIN_PASSWORD="$(openssl rand -hex 12)"
  CRYPTO_JAR="$(find /root/.m2/repository/org/springframework/security/spring-security-crypto -name 'spring-security-crypto-*.jar' | sort -V | tail -1)"
  JCL_JAR="$(find /root/.m2/repository/org/springframework/spring-jcl -name 'spring-jcl-*.jar' | sort -V | tail -1)"
  ADMIN_PASSWORD_HASH="$(gen_bcrypt "$ADMIN_PASSWORD")"
  if [ -z "$ADMIN_PASSWORD_HASH" ]; then
    echo "管理员密码哈希生成失败：请先在本机生成 BCrypt 哈希，export ADMIN_PASSWORD_HASH='\$2a\$10\$...' 后重跑本脚本"; exit 1
  fi
  sed -i -E "s|^ADMIN_PASSWORD_HASH=.*|ADMIN_PASSWORD_HASH='${ADMIN_PASSWORD_HASH}'|" "$ENV_FILE"
  printf '%s\n' "$ADMIN_PASSWORD" > "$ADMIN_PWD_FILE"
  chmod 600 "$ADMIN_PWD_FILE"
  echo "    已生成随机管理员初始密码，存于 $ADMIN_PWD_FILE（仅 root 可读），请登录后尽快改密"
  echo "    管理员账号：${ADMIN_PHONE:-13900000000}  初始密码：${ADMIN_PASSWORD}"
fi
set -a; . "$ENV_FILE"; set +a

echo "==> [7/7] 启动后端与 Nginx"
pkill -f 'fitgo-backend-0.1.0-SNAPSHOT.jar' 2>/dev/null || true
sleep 1
nohup java -Xms256m -Xmx1200m -Dfile.encoding=UTF-8 \
  -jar "$FITGO/fitgo-backend/target/fitgo-backend-0.1.0-SNAPSHOT.jar" \
  --spring.profiles.active="${SPRING_PROFILES_ACTIVE:-prod}" --server.port=18080 > "$DATA_DIR/logs/backend.log" 2>&1 &

cat > /etc/nginx/sites-available/fitgo <<EOF
server {
    listen 0.0.0.0:${ALTARE_WEB_PORT};
    server_name _;
    root ${FITGO}/fitgo-frontend/dist;
    index index.html;
    client_max_body_size 10m;
    gzip on;
    gzip_types text/plain text/css application/json application/javascript application/xml;
    location / {
        try_files \$uri \$uri/ /index.html;
    }
    location /api/v1/ {
        proxy_pass http://127.0.0.1:18080;
        proxy_set_header Host \$host;
        proxy_set_header X-Real-IP \$remote_addr;
        proxy_set_header X-Forwarded-For \$proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto \$scheme;
        proxy_read_timeout 60s;
    }
}
EOF
rm -f /etc/nginx/sites-enabled/default
ln -sfn /etc/nginx/sites-available/fitgo /etc/nginx/sites-enabled/fitgo
nginx -t
(nginx -s reload 2>/dev/null || nginx)

for i in $(seq 1 60); do
  if curl -sf http://127.0.0.1:18080/api/v1/health | grep -q '20000'; then break; fi
  sleep 2
done
if ! curl -sf http://127.0.0.1:18080/api/v1/health | grep -q '20000'; then
  echo "后端未就绪，最后 80 行日志："; tail -80 "$DATA_DIR/logs/backend.log"; exit 1
fi
echo "==> 部署完成，访问 Altare Console 中该端口对应的地址，健康检查已通过"
