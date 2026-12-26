/**
 * M-07 复盘迭代与关系延续
 *
 * <p>核心职责：复盘迭代与关系延续。对外接口：ReviewService、ReportService、EvaluationService。</p>
 * <p>写入数据表：无（只读 DT-07、DT-12、DT-13 快照与反馈）（每张表只由一个模块写入，见 scripts/db/schema.sql 表 COMMENT）。</p>
 * <p>上游依赖：M-03、M-04、M-05；跨模块只允许注入上游模块的 XxxQueryService，禁止注入对方 Mapper／Repository。</p>
 * <p>接口范围：API-26～29；负责人：潘彦翰；实现批次：批次 3。</p>
 * <p>依赖方向单向：R1 ← R2 → R3 → R4 → R5 → R6；三道防退化约束由 ArchitectureTest 构建期校验。</p>
 */
package com.gs.fitgo.review;
