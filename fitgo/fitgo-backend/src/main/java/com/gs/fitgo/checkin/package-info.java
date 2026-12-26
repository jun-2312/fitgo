/**
 * M-05 执行与打卡（枢纽）
 *
 * <p>核心职责：执行与打卡（枢纽）。对外接口：CheckinCommandService、CheckinQueryService、SummaryService。</p>
 * <p>写入数据表：DT-10 t_training_session、DT-11 t_set_record、DT-12 t_checkin_summary（每张表只由一个模块写入，见 scripts/db/schema.sql 表 COMMENT）。</p>
 * <p>上游依赖：M-03、M-04；跨模块只允许注入上游模块的 XxxQueryService，禁止注入对方 Mapper／Repository。</p>
 * <p>接口范围：API-18～21；负责人：潘彦翰；实现批次：批次 3。</p>
 * <p>依赖方向单向：R1 ← R2 → R3 → R4 → R5 → R6；三道防退化约束由 ArchitectureTest 构建期校验。</p>
 */
package com.gs.fitgo.checkin;
