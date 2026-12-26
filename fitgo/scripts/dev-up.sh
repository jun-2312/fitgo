#!/usr/bin/env bash
# 一键启动四服务（首次自动建库并载入初始化数据）
set -euo pipefail
cd "$(dirname "$0")/.."
[ -f .env ] || { echo "缺少 .env，请先 cp .env.example .env"; exit 1; }
# 若本机有 Node，则构建前端产物到 dist/（Nginx 挂载该目录）；失败时保留批次 0 占位页
if command -v npm >/dev/null 2>&1; then
  echo "== 构建前端 =="
  (cd fitgo-frontend && npm install --silent && npm run build) || \
    echo "前端构建未成功，使用占位页；批次 4 前请在 fitgo-frontend/ 手动 npm install && npm run build"
fi
docker compose up -d --build
echo "== 服务状态 =="
docker compose ps
echo "== 健康检查 =="
curl -sS "http://localhost:${NGINX_HTTP_PORT:-80}/api/v1/health" || true
echo
