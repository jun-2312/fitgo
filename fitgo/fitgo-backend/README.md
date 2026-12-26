# fitgo-backend · Spring Boot 3.2 模块化单体

- 包根 `com.gs.fitgo`，九个业务包按 M-01～M-09 划分，每包固定 `controller / application / domain / repository / job` 五层。
- 跨模块**只允许注入上游模块的 `XxxQueryService`**，禁止注入对方 Mapper／Repository；由 `ArchitectureTest` 构建期强制。
- 写操作统一在 `application` 层开启事务，事务提交后由 `DomainEventPublisher` 发布事件；数据访问一律走 MyBatis-Plus 参数化查询。
- 统一响应 `ApiResponse{code,message,data,traceId}`，错误码见 `common/exception/ErrorCode.java`（前后端共用一份枚举）。
- 批次 0 的 Controller 只提供 **API-01～API-30 的契约签名**（返回 NOT_IMPLEMENTED 占位），供三人并行；实现按批次 1～5 补齐。

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=dev   # 需本地 MySQL/Redis 或先 docker compose up
mvn -q -Dtest=ArchitectureTest test                  # 三道防退化约束
```
