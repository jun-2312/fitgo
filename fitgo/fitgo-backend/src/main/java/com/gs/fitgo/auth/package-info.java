/**
 * M-01 认证与会话
 *
 * <p>核心职责：认证与会话。对外接口：AuthService、TokenService、CurrentUserHolder。</p>
 * <p>写入数据表：DT-01 t_student（每张表只由一个模块写入，见 scripts/db/schema.sql 表 COMMENT）。</p>
 * <p>上游依赖：无；跨模块只允许注入上游模块的 XxxQueryService，禁止注入对方 Mapper／Repository。</p>
 * <p>接口范围：API-01～03；负责人：吴俊辰；实现批次：批次 1。</p>
 * <p>依赖方向单向：R1 ← R2 → R3 → R4 → R5 → R6；三道防退化约束由 ArchitectureTest 构建期校验。</p>
 */
package com.gs.fitgo.auth;
