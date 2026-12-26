/**
 * M-08 运营后台与合规审计 · domain：领域模型、状态机与业务规则。
 * 对应数据实体 DT-04 t_coach；字段口径以 scripts/db/schema.sql 为准。
 * 关键约束：业务规则内聚于本层，不依赖 Spring 与 MyBatis。
 */
package com.gs.fitgo.admin.domain;
