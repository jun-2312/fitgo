/**
 * M-04 计划编制与日课派发 · domain：领域模型、状态机与业务规则。
 * 对应数据实体 DT-07 t_training_plan、DT-08 t_daily_schedule、DT-09 t_plan_exercise；字段口径以 scripts/db/schema.sql 为准。
 * 关键约束：业务规则内聚于本层，不依赖 Spring 与 MyBatis。
 */
package com.gs.fitgo.plan.domain;
