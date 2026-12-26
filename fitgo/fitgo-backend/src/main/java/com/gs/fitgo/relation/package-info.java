/**
 * M-03 关系与授权（枢纽）
 *
 * <p>核心职责：关系与授权（枢纽）。对外接口：RelationQueryService、RelationCommandService、GrantQueryService。</p>
 * <p>写入数据表：DT-05 t_guidance_relation、DT-06 t_data_grant、DT-04 t_coach（只读）（每张表只由一个模块写入，见 scripts/db/schema.sql 表 COMMENT）。</p>
 * <p>上游依赖：M-01、M-02；跨模块只允许注入上游模块的 XxxQueryService，禁止注入对方 Mapper／Repository。</p>
 * <p>接口范围：API-06～11；负责人：莫烨煜（组长）；实现批次：批次 1。</p>
 * <p>依赖方向单向：R1 ← R2 → R3 → R4 → R5 → R6；三道防退化约束由 ArchitectureTest 构建期校验。</p>
 */
package com.gs.fitgo.relation;
