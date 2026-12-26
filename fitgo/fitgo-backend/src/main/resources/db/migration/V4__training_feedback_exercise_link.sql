-- V4：训练后反馈关联「相关动作」，供教练在反馈卡片上直接跳转替换该动作或调整计划

ALTER TABLE t_training_feedback
  ADD COLUMN exercise_name VARCHAR(80) DEFAULT NULL COMMENT '相关动作（学员上报疼痛/不适时选择，可空）' AFTER pain_parts;
