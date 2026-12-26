/**
 * M-05 执行与打卡（枢纽） · domain：领域模型、状态机与业务规则。
 * 对应数据实体 DT-10 t_training_session、DT-11 t_set_record、DT-12 t_checkin_summary；字段口径以 scripts/db/schema.sql 为准。
 * 关键约束：业务规则内聚于本层，不依赖 Spring 与 MyBatis。
 */
package com.gs.fitgo.checkin.domain;
