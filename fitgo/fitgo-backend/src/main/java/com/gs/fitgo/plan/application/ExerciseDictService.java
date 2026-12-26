package com.gs.fitgo.plan.application;

import com.gs.fitgo.common.api.dto.ExerciseDTO;

import java.util.List;

/** M-04 动作字典：内置动作 + 教练自建动作。供编制计划选用与查看默认参数。 */
public interface ExerciseDictService {

    /**
     * 列出可用动作：内置动作 + 该教练自建动作，均只返回启用项。
     *
     * @param coachId     当前教练（可为空，只返回内置动作）
     * @param muscleGroup 可选肌群过滤（胸/背/腿/肩/臂/核心）
     * @param keyword     可选名称关键字
     */
    List<ExerciseDTO.View> list(Long coachId, String muscleGroup, String keyword);

    /** 教练把自建动作存入字典（source=COACH，仅本人可见）；同名动作已存在则拒绝。 */
    ExerciseDTO.View create(Long coachId, ExerciseDTO.Create dto);

    /** 停用某个动作：内置动作仅管理员可停用，教练自建动作仅本人可停用。 */
    void disable(Long coachId, String role, Long exerciseId);

    // ---- 管理端动作库维护（/admin/exercises）：可查看含停用项、新建内置动作、编辑、启用/停用 ----

    /** 管理端动作库列表：返回全部来源（BUILTIN + COACH），可按肌群/关键字/启用状态过滤。 */
    List<ExerciseDTO.View> adminList(String muscleGroup, String keyword, Integer enabled);

    /** 管理员新建动作：落为 BUILTIN 内置动作，立即对全体教练可见。 */
    ExerciseDTO.View adminCreate(ExerciseDTO.Create dto);

    /** 管理员编辑动作：可改名称/肌群/默认参数与建议文案；已被历史计划引用的 ID 不变，回显不受影响。 */
    ExerciseDTO.View adminUpdate(Long exerciseId, ExerciseDTO.Create dto);

    /** 管理员启用/停用动作：停用不下发教练编辑器，但历史计划里的动作仍能按 ID 回显。 */
    ExerciseDTO.View setEnabled(Long exerciseId, boolean enabled);
}
