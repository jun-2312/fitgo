# resources/db/

**建库唯一来源是 `../../../scripts/db/schema.sql` 与 `init_data.sql`**（由 docker-compose 挂载到 MySQL initdb）。
此处不复制 DDL，避免两处不一致；各模块 Mapper 的字段命名以该 schema 为准。
