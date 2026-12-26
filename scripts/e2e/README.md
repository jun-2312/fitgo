# 端到端回归脚本（scripts/e2e）

全部使用 Node.js 18+ 原生 `fetch`，无需安装依赖；默认访问 `http://localhost:8080/api/v1`，可用环境变量 `FITGO_BASE` 覆盖。

| 脚本 | 作用 | 前置条件 |
| --- | --- | --- |
| `e2e_full.mjs` | 全链路回归（登录/画像/绑定/授权/计划/打卡/复盘/评价/管理端/通知/暂停恢复…） | 后端已启动；数据库为初始种子状态（学员 0、教练 2） |
| `p0_concurrency_check.mjs` | P0 真实并发与幂等重放验证（并发派发/打卡/撤回/暂停） | 后端已启动；数据库干净 |
| `e2e_fix_check.mjs` | 缺陷修复回归（评价空态、暂停恢复、权限等） | 后端已启动；数据库干净 |
| `p1_features_check.mjs` | P1 功能验证（管理端分页、动作库 CRUD、通知分页/未读、登录口令校验） | 后端已启动；dev profile（验证码明文 devCode） |
| `insight_features_check.mjs` | 训练洞察增强验证（身体数据 CRUD、训练后反馈闭环、负荷/恢复度、教练工作台周历、动作库教学字段、周报/档案导出） | 后端已启动；dev profile；无可用演示学员时自动注册并绑定教练 1001 |
| `t_copy.mjs` | 复制计划版本验证 | 后端已启动；依赖 `e2e_full.mjs` 产生的上下文或按脚本内说明准备 |

## 本地执行

```bash
# 1. 重置数据库（注意：会清空业务数据）
mysql -h127.0.0.1 -ufitgo -pchange_me fitgo < fitgo/scripts/db/schema.sql   # 或直接清空业务表后重启后端让迁移自动补种子
# 2. 启动后端（首次启动会自动执行 classpath:db/migration 下的 V1/V2）
java -jar fitgo-backend/target/fitgo-backend-0.1.0-SNAPSHOT.jar
# 3. 运行脚本
node scripts/e2e/e2e_full.mjs
node scripts/e2e/p1_features_check.mjs
```

说明：`e2e_full.mjs` 与 `p0_concurrency_check.mjs` 假定数据库处于初始种子状态，请勿在已有大量测试数据的库上重复运行；CI 每次使用全新的 MySQL/Redis 服务容器。
