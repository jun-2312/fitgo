package com.gs.fitgo.plan.repository;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gs.fitgo.plan.domain.PlanTemplate;
import org.apache.ibatis.annotations.Mapper;

/** M-04 repository：映射 t_plan_template（教练计划模板）。 */
@Mapper
public interface PlanTemplateMapper extends BaseMapper<PlanTemplate> {}
