#!/usr/bin/env bash
# 构建期三道防退化约束校验（批次 1 起随代码提交）
set -euo pipefail
cd "$(dirname "$0")/../fitgo-backend"
mvn -q -Dtest=ArchitectureTest test
echo "ArchUnit 三道约束通过：Application 层对外 / 依赖单向 / 单表单写模块。"
