#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
docker compose down
echo "已停止（数据卷保留）。如需彻底清空：docker compose down -v"
