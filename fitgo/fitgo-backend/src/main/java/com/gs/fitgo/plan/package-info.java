/**
 * M-04 计划编制与日课派发
 *
 * <p>核心职责：计划编制与日课派发。对外接口：PlanQueryService、PlanCommandService、ScheduleService。</p>
 * <p>写入数据表：DT-07 t_training_plan、DT-08 t_daily_schedule、DT-09 t_plan_exercise（每张表只由一个模块写入，见 scripts/db/schema.sql 表 COMMENT）。</p>
 * <p>上游依赖：M-02、M-03；跨模块只允许注入上游模块的 XxxQueryService，禁止注入对方 Mapper／Repository。</p>
 * <p>接口范围：API-13～17；负责人：吴俊辰；实现批次：批次 2。</p>
 * <p>依赖方向单向：R1 ← R2 → R3 → R4 → R5 → R6；三道防退化约束由 ArchitectureTest 构建期校验。</p>
 */
package com.gs.fitgo.plan;
