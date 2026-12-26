# 健行 FitGo · 健身训练打卡与计划管理系统

广州商学院　软件工程课程综合实践　|　实验三～七成果承接工程

**组长：莫烨煜（202406120124）　成员：吴俊辰　成员：潘彦翰**

> 本仓库已完成**批次 0 脚手架 + 批次 1～4 主要编码**（M-01～M-09、API-01～30、P-01～P-20 全部落地）。需求、架构、详细设计与界面基线见 `交付文档/项目整体框架与编码基线（实验三至七整理）.docx` 第七章；包名、类名、路由、表名、错误码均与该基线编号体系对齐，禁止另起炉灶。

## 一、一句话口径

教练指导制、面向个人学员的响应式 Web／H5 应用；**全系统枢纽＝教练—学员 1 对 1 绑定关系 + 四类逐项授权（默认全关）**，服务端 `@RequireGrant` 切面强制，前端隐藏不算安全手段。架构为**模块化单体**，不做微服务。

## 二、一键启动

```bash
cp .env.example .env          # 按模板填写密钥与口令
docker compose up -d --build  # 启动 app / mysql / redis / nginx 四服务
docker compose ps            # 查看状态
```

首次启动 MySQL 会自动执行 `scripts/db/schema.sql`（14 张表 + IDX-01～08）与 `scripts/db/init_data.sql`（教练、动作库、字典、枚举）。

- 前端入口：`http://localhost/`（Nginx 静态托管 `fitgo-frontend/dist`）
- 后端接口：`http://localhost/api/v1/**`，统一响应 `{code, message, data, traceId}`
- 健康检查：`GET http://localhost/api/v1/health` → `{"code":20000,...}`
- OpenAPI：`http://localhost/api/v1/swagger-ui.html`（dev 环境）

本地单独调试：

```bash
cd fitgo-backend && mvn spring-boot:run -Dspring-boot.run.profiles=dev
cd fitgo-frontend && npm install && npm run dev
```

## 三、目录索引

| 目录 | 内容 | 对齐编号 |
|---|---|---|
| `fitgo-backend/` | Spring Boot 3.2 模块化单体，`com.gs.fitgo` 九个包 | M-01～M-09、API-01～30、DT-01～14 |
| `fitgo-frontend/` | Vue 3 + TS + Vite，四组页面 | P-01～P-20、BP-1～BP-5 |
| `scripts/db/` | `schema.sql` / `init_data.sql`，建库唯一来源 | DT-01～14、IDX-01～08 |
| `scripts/` | 启动、建库、ArchUnit 校验脚本 | 批次 0 检查点 |
| `nginx/` | TLS 终止、静态资源、gzip、反代、限流 | E-06、安全基线 |
| `docs/` | 三份说明书与报告册的只读归档索引 | 需求／概要／详细设计 |

## 四、编号体系（唯一权威口径）

| 前缀 | 含义 | 范围 |
|---|---|---|
| S / R / FR / UC / DT / RS / SC / NFR | 主流程／需求域／功能需求／用例／数据实体／关系状态／场景／非功能 | S1–S6、R1–R6、FR-01～15、UC-01～24、DT-01～14、RS-01～07、SC-01～08、NFR 30 条 |
| P / M / CMP / API / E | 页面／模块／公用组件／内部接口／外部系统 | P-01～20、M-01～09、CMP-01～06、API-01～30、E-01～07 |
| IDX / SD-DD / ACT / ST / FT / GA | 索引／顺序图／活动图／状态图／故障／验收 | IDX-01～08 等 |

引用顺序：**需求报告分析书 → 概要设计说明书 V1.0 → 详细设计说明书（简洁UI版）→ 实验报告册**。冲突按此顺序裁定，禁止在代码中引入新编号、新角色或新授权项（范围边界见第八节）。

## 五、协作规则（实验三）

- 主分支 `main` 保护，禁止直接 push；分支命名 `feature/<成员>-<模块编号>`，如 `feature/myy-M-03`。
- 提交信息带模块编号：`M-03: 逐项授权事务与授权变更事件`。
- 接口契约（API-01～30 的 DTO、错误码枚举、OpenAPI）由组长统一维护，变更需评审；每日合并一次。
- 写权限：每张表只由一个模块写入（见 `scripts/db/schema.sql` 表注释）；跨模块只允许注入上游模块的 `XxxQueryService`，禁止注入对方 Mapper／Repository。

## 六、编码检查点（批次 1 已完成）

1. **契约先行**：`ErrorCode.java`、`ApiResponse.java`、30 个接口签名、`types/dto.ts` 与 `types/errorCode.ts` 已落地并逐项对齐。
2. **枢纽先行**：`JwtAuthenticationFilter` + 无状态过滤链、`GrantAspect` C1～C4 联合判定、`RelationStateMachine` T-01～T-10、`IdempotencyGuard` 双重幂等已由骨架改为真实实现。
3. **数据库先行**：`scripts/db/schema.sql` 14 表与 IDX-01～08 为唯一建库来源，各模块 Mapper 均按表归属写入。
4. **防退化**：`ArchitectureTest.java`（ArchUnit 五条规则）与 `tools/verify_code.py`、`tools/verify_symbols.py`、`tools/verify_tests.py`、`tools/verify_java_compile.py` 静态/编译校验；前端 `vue-tsc --noEmit && vite build` 已通过。
5. **测试补齐**：`src/test/java` 下 8 个 JUnit 5 + Mockito 测试类（36 个 `@Test`），覆盖状态机、Epley 1RM、C1～C4 切面、幂等、JWT 轮换、令牌家族、错误码跨语言契约；本机已用户级安装 JDK 17 + Maven 3.9.16，直接 `mvn test` 即可。

## 七、开发批次

| 批次 | 内容 | 负责人 | 状态 |
|---|---|---|---|
| 0 脚手架 | 本仓库 | 莫烨煜 | 已完成 |
| 1 枢纽与横切 | M-01、M-09、M-03 | 莫烨煜 + 吴俊辰（M-01） | 已完成 |
| 2 上游基础 | M-02、M-04 | 吴俊辰 | 已完成 |
| 3 下游业务 | M-05、M-06、M-07 | 潘彦翰 | 已完成 |
| 4 后台与界面收口 | M-08、20 页前端 | 三人按模块 | 已完成 |
| 5 联调与自测 | 全链路 S1–S6、阈值、前后端契约 | 莫烨煜 | 已完成（本机 HTTP 联调 + JDK17/Maven 编译测试；容器联调待补） |
| 6 编码收口 | 会话治理、单元测试、全量回归 | 莫烨煜 | 已完成（`mvn test` 36/36 + ArchUnit 5/5；仅容器联调待补） |

## 八、范围边界（禁止扩张）

不做医疗诊断与康复处方、场馆经营与线下约课、开放社区与排行榜、通用计划模板市场、独立后台运营平台、原生 App。健康限制字段只作降强度提示，不构成诊断结论。

对象存储／短信网关无真实凭证时按 E-01～E-07 降级策略使用 `common.outbound.HttpOutboundClient` 桩实现，核心链路（登录、授权校验、关系状态判定、打卡写入）不得因外部故障失败。

## 九、批次 1～6 编码实现状态

**后端**（175 个 Java 文件）：M-01 短信验证码／登录注册／JWT 双令牌与刷新轮换；M-09 无状态过滤链、C1～C4 切面、审计、限流、TraceId、站内消息、照片签名、事件；M-03 RS_01～07 状态机、四类逐项授权、C3 容量、授权缓存与撤销 ≤1 s；M-02 体测→画像标签与目标基线；M-04 计划版本／日课展开／派发提醒；M-05 逐组打卡（幂等、Epley 1RM、容量、执行率、≤5 s 同步）；M-06 看板／点评／提问／回复；M-07 复盘结论／评价；M-08 审计日志检索。30 个 API 已无 `NOT_IMPLEMENTED` 占位。

**前端**：`types/dto.ts` 与 9 个 api 模块全部强类型化；P-01～P-20 简洁 UI 页面均可实际操作并调用真实接口，`App.vue` 提供角色导航与退出。

**依赖倒置**：`common.port` 定义 `GrantPolicy` / `CoachDirectory` / `AccountDirectory` / `RelationFlowPort`，由 M-03 / M-08 实现，保证 common 只依赖 M-01、业务模块单向依赖上游 QueryService，满足 ArchUnit 五条规则。

**批次 6 会话治理**：`JwtTokenService.issueRefreshToken` 增加 `accessId` 重载，`AuthCommandServiceImpl.issue()` 为 access / refresh 生成独立 jti 组成令牌家族，刷新时精确吊销旧 access 与旧 refresh；`utils/request.ts` 增加 `refreshOnce()` 单飞、令牌已换发短路重放、认证端点排除重试与刷新失败清会话，业务页面无需自行处理 40102/40103。

**本地联调账号**（`SMS_CHANNEL=stub` 时 API-01 返回 `devCode`，登录页自动填入）：
- 学员：任意合法手机号，首次登录自动注册；建议 `13800138000`。
- 教练：`13800001001`～`13800001020`（对应种子教练 1001～1020，`phone_digest` 与 `DesensitizeUtil.digest` 一致）。
- 管理员：`13900000000`（`ADMIN_PHONE` 可覆盖）。

**部署环境（`deploy/altare-*.sh`，prod profile）安全口径**：`ProdSecurityGuard` 会拒绝 `stub` 短信通道、`devCode` 回显与源码默认密钥/管理员哈希。部署脚本自动切到 `SPRING_PROFILES_ACTIVE=prod`、`SMS_CHANNEL=console`、`SMS_DEV_CODE=false`、`JWT_COOKIE_SECURE=true`，并随机生成管理员初始密码（打印一次并存到 `/opt/fitgo-data/admin-initial-password.txt`）。`console` 通道下验证码只写后端日志、不经接口返回，演示注册时用 `grep DEMO-SMS /opt/fitgo-data/logs/backend.log | tail -1` 取码。

**成绩与统计口径**：明细页与成绩曲线统一按 `1–10 次且 RPE ≥ 6 且重量 > 0` 才计 `estimated1Rm`，其余组返回空并标「不计入」；自重/计时动作（重量=0）走有效次数/用时指标画进步曲线。执行率只对「当日有派发日课」的日期计算，无计划日（自由训练）不再虚报 100%，汇总与阶段报告共用同一 RPE 过滤口径。

**主链路操作顺序**：学员登录 → P-02 体测 → P-04 选教练发起申请 → 教练登录 P-05 确认 → 学员 P-06 逐项授权（关系转 RS_04）→ 教练 P-08 编计划并派发 → 学员 P-09 今日任务 → P-10 逐组打卡 → P-11 汇总 / 教练 P-12 看板 → P-15 复盘 → P-17 撤销或解绑。撤销授权后教练端 ★ 接口立即返回 40901。

**校验命令**（工作区根目录执行）：

```bash
python tools/verify_code.py       # 引用完整性 / 括号 / 占位清零 / 前后端路径与错误码
python tools/verify_symbols.py    # 方法名与 @Value 配置键引用
python tools/verify_tests.py      # 8 个测试类结构 / 引用 / 括号静态校验
python tools/verify_java_compile.py   # javac 1.8 真实编译纯 JDK 类 + 领域规则探针
python tools/integration/run_batch5.py     # 批次 5/6 全链路联调（服务端 + 前端 api 层 + 会话治理回归）
cd fitgo/fitgo-frontend && npm run build   # vue-tsc --noEmit && vite build
# JDK 17 + Maven 测试（用户级安装：%LOCALAPPDATA%\Programs\Java\jdk-17 与 Apache\apache-maven-3.9.16）
# mvn 包装脚本自动指定 JDK 17；系统 java 命令仍为 Java 8
cd fitgo/fitgo-backend && mvn -B clean test
```

**批次 5 联调结果**：当时本机无 Docker / JDK 17 / Maven，故以「从源码抽取契约 + 按 Java 源码语义复刻 HTTP 服务 + 真实 HTTP 请求」执行，
`tools/integration/` 下为联调台（契约抽取器、mock 服务、主链路执行器、前端链路脚本）。
服务端主链路 **68/68 通过**、前端 api 层 **22/22 通过**、契约核验 **7 项全通过**，
覆盖登录/刷新轮换、RS_01→RS_07 状态迁移、四类逐项授权、C1～C4 门禁、C3 20 人容量、幂等与 Epley 1RM、复盘续约、撤销 ≤1 s 生效与解绑回收。
联调发现并修复 5 项问题（会话治理拦截器、解绑审计角色、授权变更状态校验、P-09→P-10 与 P-12 的 UI 联动），详见 `output/批次5联调报告.md` 与 `output/批次5联调结果.json`。

**批次 6 收口结果**：新增 `tools/integration/frontend_refresh_chain.mjs` 与联调台测试钩子，会话治理回归 **10/10 通过**（并发失效请求只触发一次 API-03、Pinia 换发新令牌、刷新失败清会话）；
后端补 8 个测试类 / 36 个 `@Test`，`verify_tests.py` 87 项静态校验通过，`javac 1.8` 真实编译 10 个纯 JDK 类并运行 Epley / 容量 / 错误码 / ThreadLocal 探针通过；
原先"access 与 refresh 共用 jti"的约束已改为令牌家族轮换 + 前端自动重放。报告见 `output/批次5联调报告.md` 第五、六章。

**JDK 17 / Maven 环境**：已按用户级安装 OpenJDK 17（`%LOCALAPPDATA%\Programs\Java\jdk-17`，17+35）与 Apache Maven 3.9.16（`%LOCALAPPDATA%\Programs\Apache\apache-maven-3.9.16`）；
`%LOCALAPPDATA%\Programs\bin` 已加入用户 PATH，其中 `mvn.cmd` / `mvn17.cmd` 自动设置 `JAVA_HOME` 为 JDK 17，`java17.cmd` 可单独用 17 运行；**系统 `JAVA_HOME` 与 `java` 命令仍保持 Java 8**，不影响 Tomcat 8.5 等旧环境。安装脚本 `tools/install_jdk17_maven_user.py`，Maven `conf/settings.xml` 已写入腾讯云镜像与 `~/.m2/fitgo-repository`。
`mvn -B clean test` 真实编译 **175 个源文件 / 9 个测试类**，`Tests run: 36, Failures: 0, Errors: 0, Skipped: 0`，**BUILD SUCCESS**（离线 `-o` 复跑 24s）。
其中 `ArchitectureTest` 5 条防退化规则全部通过（跨模块 Mapper、依赖方向、领域层不外泄、Mapper 归属、common 只依赖 M-01）。完整日志 `output/mvn-test.log`、`output/mvn-test-offline.log`。

**当前限制**：仅剩 `docker compose up -d --build` 容器全链路联调需在具备 Docker 的环境补跑（Dockerfile 已使用 `maven:3.9-eclipse-temurin-17`）。
