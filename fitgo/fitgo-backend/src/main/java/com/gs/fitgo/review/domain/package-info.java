/**
 * M-07 复盘迭代与关系延续 · domain：领域模型、状态机与业务规则。
 * 对应数据实体 无（只读 DT-07、DT-12、DT-13 快照与反馈）；字段口径以 scripts/db/schema.sql 为准。
 * 关键约束：业务规则内聚于本层，不依赖 Spring 与 MyBatis。
 */
package com.gs.fitgo.review.domain;
