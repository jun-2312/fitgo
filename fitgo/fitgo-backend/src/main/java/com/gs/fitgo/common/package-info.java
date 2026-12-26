/**
 * M-09 公用支撑与横切
 *
 * <p>核心职责：公用支撑与横切。对外接口：GrantAspect、NotifyService、PhotoService、DictService、AuditLogger、HttpOutboundClient。</p>
 * <p>写入数据表：DT-14 t_audit_log（独立事务）（每张表只由一个模块写入，见 scripts/db/schema.sql 表 COMMENT）。</p>
 * <p>上游依赖：仅 M-01；跨模块只允许注入上游模块的 XxxQueryService，禁止注入对方 Mapper／Repository。</p>
 * <p>接口范围：横切全部（CMP-01～06）；负责人：莫烨煜（组长）；实现批次：批次 1。</p>
 * <p>依赖方向单向：R1 ← R2 → R3 → R4 → R5 → R6；三道防退化约束由 ArchitectureTest 构建期校验。</p>
 */
package com.gs.fitgo.common;
