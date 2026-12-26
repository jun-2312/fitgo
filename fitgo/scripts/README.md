# scripts/

| 脚本 | 用途 |
|---|---|
| `dev-up.sh` | 一键构建并启动 app / mysql / redis / nginx |
| `dev-down.sh` | 停止服务（保留数据卷） |
| `init-db.sh` | 手动执行 `db/schema.sql` + `db/init_data.sql` |
| `archunit-check.sh` | 运行 `ArchitectureTest`，校验三道防退化约束 |
| `db/schema.sql` | **建库唯一来源**：14 张表 + IDX-01～08，按外键依赖分 5 段 |
| `db/init_data.sql` | 教练资质、动作库、四类授权项字典、状态机与错误码枚举 |

`db/` 目录由 `docker-compose.yml` 挂载到 MySQL 的 `/docker-entrypoint-initdb.d`，仅在**数据卷首次创建**时按文件名顺序自动执行；已有数据卷需重建时用 `init-db.sh`，或 `docker compose down -v` 后重新 `dev-up.sh`。
