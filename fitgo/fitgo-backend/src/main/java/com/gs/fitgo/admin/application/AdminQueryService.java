package com.gs.fitgo.admin.application;

import com.gs.fitgo.common.api.PageResult;

import java.util.List;
import java.util.Map;

/** M-08 对外只读接口：轻量审核后台概览（教练资质与服务状态，仅元数据）。 */
public interface AdminQueryService {
    Map<String, Object> overview();

    /** 教练审核列表：certStatus 为空时返回全部，按资质状态与创建时间排序。 */
    List<Map<String, Object>> coaches(String certStatus);
    /** 学员管理列表（姓名/状态/最近关系，脱敏）。 */
    List<Map<String, Object>> students(String keyword);
    /** 互动与反馈列表（管理员只读治理视角）。 */
    List<Map<String, Object>> feedback(int limit);
    /** 学员评价明细。 */
    List<Map<String, Object>> evaluations(int limit);
    /** 教练评分聚合。 */
    List<Map<String, Object>> coachRatings();

    /** 教练审核列表分页：page 从 1 开始，size 1~100。 */
    PageResult<Map<String, Object>> coachesPage(String certStatus, int page, int size);
    /** 学员管理列表分页（keyword 匹配姓名/昵称/ID）。 */
    PageResult<Map<String, Object>> studentsPage(String keyword, int page, int size);
    /** 互动与反馈列表分页。 */
    PageResult<Map<String, Object>> feedbackPage(int page, int size);
    /** 学员评价明细分页。 */
    PageResult<Map<String, Object>> evaluationsPage(int page, int size);
}
