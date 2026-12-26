/**
 * M-03 关系与授权（枢纽） · domain：领域模型、状态机与业务规则。
 * 对应数据实体 DT-05 t_guidance_relation、DT-06 t_data_grant、DT-04 t_coach（只读）；字段口径以 scripts/db/schema.sql 为准。
 * 关键约束：关系状态 RS_01～RS_07 与四类授权项状态在任意时刻一致（IDX-06）。
 */
package com.gs.fitgo.relation.domain;
