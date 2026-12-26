package com.gs.fitgo.plan.application;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.gs.fitgo.common.api.dto.ExerciseDTO;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.common.util.SnowflakeId;
import com.gs.fitgo.plan.domain.ExerciseDict;
import com.gs.fitgo.plan.repository.ExerciseDictMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 动作字典实现：内置 27 个动作（init_data.sql 种子）+ 教练自建动作。
 * 肌群统一归一到报表口径 6 大组，保证「按动作统计」与「按肌群周组数」用的是同一套归属。
 */
@Service
public class ExerciseDictServiceImpl implements ExerciseDictService {

    /** 报表口径的 6 大肌群，顺序即前端展示顺序。 */
    static final List<String> GROUPS = List.of("胸", "背", "腿", "肩", "臂", "核心");
    /** 教练习惯叫法 -> 规范肌群；写错或有歧义的直接拒绝，不猜。 */
    private static final Map<String, String> ALIAS = Map.ofEntries(
            Map.entry("胸肌", "胸"), Map.entry("胸部", "胸"), Map.entry("chest", "胸"),
            Map.entry("背阔", "背"), Map.entry("背部", "背"), Map.entry("back", "背"),
            Map.entry("臀", "腿"), Map.entry("腿/臀", "腿"), Map.entry("腿部", "腿"), Map.entry("leg", "腿"),
            Map.entry("肩部", "肩"), Map.entry("肩袖", "肩"), Map.entry("shoulder", "肩"),
            Map.entry("手臂", "臂"), Map.entry("二头", "臂"), Map.entry("三头", "臂"), Map.entry("arm", "臂"),
            Map.entry("腹", "核心"), Map.entry("腰腹", "核心"), Map.entry("腹部", "核心"), Map.entry("core", "核心"));

    private static final int NAME_MAX = 60;

    private final ExerciseDictMapper mapper;

    public ExerciseDictServiceImpl(ExerciseDictMapper mapper) { this.mapper = mapper; }

    @Override
    @Transactional(readOnly = true)
    public List<ExerciseDTO.View> list(Long coachId, String muscleGroup, String keyword) {
        String group = muscleGroup == null || muscleGroup.isBlank() ? null : normalizeGroup(muscleGroup, false);
        String kw = keyword == null ? "" : keyword.trim();
        // 教练编制视角：内置动作 + 本人自建动作；
        // 学员/管理员视角（coachId 为空）：全部启用动作（含教练自建），
        // 这样学员计划里出现的任何动作都能按名称查到要点与示范链接，不会因为不是内置动作而查不到。
        var q = Wrappers.<ExerciseDict>lambdaQuery()
                .eq(ExerciseDict::getEnabled, 1)
                .eq(group != null, ExerciseDict::getMuscleGroup, group)
                .like(!kw.isEmpty(), ExerciseDict::getName, kw)
                .and(coachId != null, w -> w.eq(ExerciseDict::getSource, "BUILTIN")
                        .or().eq(ExerciseDict::getOwnerCoachId, coachId));
        List<ExerciseDict> rows = mapper.selectList(q);
        List<ExerciseDTO.View> out = new ArrayList<>();
        for (ExerciseDict e : rows) out.add(view(e));
        // 按 6 大肌群顺序、组内按动作名称稳定排序，前端下拉不会跳来跳去
        out.sort((a, b) -> {
            int g = Integer.compare(GROUPS.indexOf(a.getMuscleGroup()), GROUPS.indexOf(b.getMuscleGroup()));
            if (g != 0) return g;
            return a.getName().compareTo(b.getName());
        });
        return out;
    }

    @Override
    @Transactional
    public ExerciseDTO.View create(Long coachId, ExerciseDTO.Create dto) {
        if (coachId == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        if (dto == null || dto.getName() == null || dto.getName().trim().isEmpty()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "动作名称不能为空");
        }
        String name = dto.getName().trim();
        if (name.length() > NAME_MAX) {
            throw new BizException(ErrorCode.PARAM_INVALID, "动作名称最长 " + NAME_MAX + " 个字");
        }
        String group = normalizeGroup(dto.getMuscleGroup(), true);

        // 同名去重：内置或本人自建有同名就不重复建，避免字典里出现两条「深蹲」
        Long dup = mapper.selectCount(Wrappers.<ExerciseDict>lambdaQuery()
                .eq(ExerciseDict::getName, name)
                .and(w -> w.eq(ExerciseDict::getSource, "BUILTIN").or().eq(ExerciseDict::getOwnerCoachId, coachId)));
        if (dup != null && dup > 0) {
            throw new BizException(ErrorCode.PARAM_INVALID, "动作库里已有同名动作「" + name + "」，直接选用即可");
        }

        ExerciseDict e = new ExerciseDict();
        e.setExerciseId(SnowflakeId.next());
        e.setName(name);
        e.setMuscleGroup(group);
        e.setEquipment(trimToNull(dto.getEquipment()));
        e.setDefaultSets(bounded(dto.getSets(), 3, 1, 10, "组数"));
        e.setDefaultReps(bounded(dto.getReps(), 10, 1, 30, "次数"));
        e.setDefaultIntensityPct(bounded(dto.getIntensityPct(), 65, 30, 100, "强度百分比"));
        e.setDefaultRestSec(bounded(dto.getRestSec(), 90, 30, 300, "组间歇"));
        e.setDefaultRpe(rpe(dto.getRpe()));
        e.setWarmup(trimToNull(dto.getWarmup()));
        e.setSubstitute(trimToNull(dto.getSubstitute()));
        e.setStopCondition(trimToNull(dto.getStopCondition()));
        e.setDemoUrl(demoUrl(dto.getDemoUrl()));
        e.setKeyPoints(longText(dto.getKeyPoints(), 500, "动作要点"));
        e.setCommonMistakes(longText(dto.getCommonMistakes(), 500, "常见错误"));
        e.setSource("COACH");
        e.setOwnerCoachId(coachId);
        e.setEnabled(1);
        e.setCreatedAt(LocalDateTime.now());
        e.setUpdatedAt(LocalDateTime.now());
        mapper.insert(e);
        return view(e);
    }

    @Override
    @Transactional
    public void disable(Long coachId, String role, Long exerciseId) {
        ExerciseDict e = mapper.selectById(exerciseId);
        if (e == null) throw new BizException(ErrorCode.PARAM_INVALID, "动作不存在");
        boolean admin = "ADMIN".equals(role);
        boolean builtin = "BUILTIN".equals(e.getSource());
        if (builtin && !admin) {
            throw new BizException(ErrorCode.FORBIDDEN_ROLE, "内置动作只能由管理员停用");
        }
        if (!builtin && !admin && (coachId == null || !coachId.equals(e.getOwnerCoachId()))) {
            throw new BizException(ErrorCode.FORBIDDEN_ROLE, "只能停用自己添加到动作库的动作");
        }
        e.setEnabled(0);
        e.setUpdatedAt(LocalDateTime.now());
        mapper.updateById(e);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ExerciseDTO.View> adminList(String muscleGroup, String keyword, Integer enabled) {
        String group = muscleGroup == null || muscleGroup.isBlank() ? null : normalizeGroup(muscleGroup, false);
        String kw = keyword == null ? "" : keyword.trim();
        Integer en = enabled == null ? null : (enabled == 0 ? 0 : 1);
        List<ExerciseDict> rows = mapper.selectList(Wrappers.<ExerciseDict>lambdaQuery()
                .eq(group != null, ExerciseDict::getMuscleGroup, group)
                .like(!kw.isEmpty(), ExerciseDict::getName, kw)
                .eq(en != null, ExerciseDict::getEnabled, en)
                .orderByAsc(ExerciseDict::getExerciseId));
        List<ExerciseDTO.View> out = new ArrayList<>();
        for (ExerciseDict e : rows) out.add(view(e));
        out.sort((a, b) -> {
            int g = Integer.compare(GROUPS.indexOf(a.getMuscleGroup()), GROUPS.indexOf(b.getMuscleGroup()));
            if (g != 0) return g;
            return a.getName().compareTo(b.getName());
        });
        return out;
    }

    @Override
    @Transactional
    public ExerciseDTO.View adminCreate(ExerciseDTO.Create dto) {
        if (dto == null || dto.getName() == null || dto.getName().trim().isEmpty()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "动作名称不能为空");
        }
        String name = requireName(dto.getName());
        String group = normalizeGroup(dto.getMuscleGroup(), true);
        Long dup = mapper.selectCount(Wrappers.<ExerciseDict>lambdaQuery().eq(ExerciseDict::getName, name));
        if (dup != null && dup > 0) {
            throw new BizException(ErrorCode.PARAM_INVALID, "动作库里已有同名动作「" + name + "」，请直接编辑已有动作");
        }
        ExerciseDict e = new ExerciseDict();
        e.setExerciseId(SnowflakeId.next());
        e.setName(name);
        e.setMuscleGroup(group);
        fillDefaults(e, dto);
        e.setSource("BUILTIN");
        e.setOwnerCoachId(null);
        e.setEnabled(1);
        LocalDateTime now = LocalDateTime.now();
        e.setCreatedAt(now);
        e.setUpdatedAt(now);
        mapper.insert(e);
        return view(e);
    }

    @Override
    @Transactional
    public ExerciseDTO.View adminUpdate(Long exerciseId, ExerciseDTO.Create dto) {
        ExerciseDict e = requireExercise(exerciseId);
        if (dto == null || dto.getName() == null || dto.getName().trim().isEmpty()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "动作名称不能为空");
        }
        String name = requireName(dto.getName());
        Long dup = mapper.selectCount(Wrappers.<ExerciseDict>lambdaQuery()
                .eq(ExerciseDict::getName, name)
                .ne(ExerciseDict::getExerciseId, exerciseId));
        if (dup != null && dup > 0) {
            throw new BizException(ErrorCode.PARAM_INVALID, "动作库里已有同名动作「" + name + "」");
        }
        e.setName(name);
        e.setMuscleGroup(normalizeGroup(dto.getMuscleGroup(), true));
        fillDefaults(e, dto);
        e.setUpdatedAt(LocalDateTime.now());
        mapper.updateById(e);
        return view(e);
    }

    @Override
    @Transactional
    public ExerciseDTO.View setEnabled(Long exerciseId, boolean enabled) {
        ExerciseDict e = requireExercise(exerciseId);
        e.setEnabled(enabled ? 1 : 0);
        e.setUpdatedAt(LocalDateTime.now());
        mapper.updateById(e);
        return view(e);
    }

    private ExerciseDict requireExercise(Long exerciseId) {
        ExerciseDict e = exerciseId == null ? null : mapper.selectById(exerciseId);
        if (e == null) throw new BizException(ErrorCode.PARAM_INVALID, "动作不存在");
        return e;
    }

    private static String requireName(String raw) {
        String name = raw.trim();
        if (name.length() > NAME_MAX) {
            throw new BizException(ErrorCode.PARAM_INVALID, "动作名称最长 " + NAME_MAX + " 个字");
        }
        return name;
    }

    /** 默认训练参数与建议文案统一校验并写入实体，创建与编辑共用。 */
    private static void fillDefaults(ExerciseDict e, ExerciseDTO.Create dto) {
        e.setEquipment(trimToNull(dto.getEquipment()));
        e.setDefaultSets(bounded(dto.getSets(), 3, 1, 10, "组数"));
        e.setDefaultReps(bounded(dto.getReps(), 10, 1, 30, "次数"));
        e.setDefaultIntensityPct(bounded(dto.getIntensityPct(), 65, 30, 100, "强度百分比"));
        e.setDefaultRestSec(bounded(dto.getRestSec(), 90, 30, 300, "组间歇"));
        e.setDefaultRpe(rpe(dto.getRpe()));
        e.setWarmup(trimToNull(dto.getWarmup()));
        e.setSubstitute(trimToNull(dto.getSubstitute()));
        e.setStopCondition(trimToNull(dto.getStopCondition()));
        e.setDemoUrl(demoUrl(dto.getDemoUrl()));
        e.setKeyPoints(longText(dto.getKeyPoints(), 500, "动作要点"));
        e.setCommonMistakes(longText(dto.getCommonMistakes(), 500, "常见错误"));
    }

    /** 示范链接可为空；非空时必须是 http(s) 地址，拒绝 javascript: 等危险协议。 */
    private static String demoUrl(String raw) {
        String v = trimToNull(raw);
        if (v == null) return null;
        if (v.length() > 300) throw new BizException(ErrorCode.PARAM_INVALID, "示范链接最长 300 个字符");
        String lower = v.toLowerCase();
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
            throw new BizException(ErrorCode.PARAM_INVALID, "示范链接需以 http:// 或 https:// 开头");
        }
        return v;
    }

    private static String longText(String raw, int max, String label) {
        String v = trimToNull(raw);
        if (v == null) return null;
        if (v.length() > max) throw new BizException(ErrorCode.PARAM_INVALID, label + "最多 " + max + " 个字");
        return v;
    }

    static String normalizeGroup(String raw, boolean required) {
        if (raw == null || raw.isBlank()) {
            if (required) throw new BizException(ErrorCode.PARAM_INVALID, "请选择肌群：胸 / 背 / 腿 / 肩 / 臂 / 核心");
            return null;
        }
        String g = raw.trim();
        String alias = ALIAS.get(g.toLowerCase());
        if (alias != null) g = alias;
        if (!GROUPS.contains(g)) {
            throw new BizException(ErrorCode.PARAM_INVALID,
                    "肌群只能填 胸 / 背 / 腿 / 肩 / 臂 / 核心 之一（常见别称会自动归一），收到：" + raw);
        }
        return g;
    }

    private static Integer bounded(Integer v, int def, int min, int max, String label) {
        if (v == null) return def;
        if (v < min || v > max) {
            throw new BizException(ErrorCode.PARAM_INVALID, label + "需在 " + min + "-" + max + " 之间");
        }
        return v;
    }

    private static BigDecimal rpe(BigDecimal v) {
        if (v == null) return null;
        if (v.compareTo(BigDecimal.ONE) < 0 || v.compareTo(BigDecimal.TEN) > 0) {
            throw new BizException(ErrorCode.PARAM_INVALID, "目标 RPE 需在 1-10 之间");
        }
        return v;
    }

    private static String trimToNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private static ExerciseDTO.View view(ExerciseDict e) {
        ExerciseDTO.View v = new ExerciseDTO.View();
        v.setExerciseId(e.getExerciseId());
        v.setName(e.getName());
        v.setMuscleGroup(e.getMuscleGroup());
        v.setEquipment(e.getEquipment());
        v.setDefaultSets(e.getDefaultSets());
        v.setDefaultReps(e.getDefaultReps());
        v.setDefaultIntensityPct(e.getDefaultIntensityPct());
        v.setDefaultRestSec(e.getDefaultRestSec());
        v.setDefaultRpe(e.getDefaultRpe());
        v.setWarmup(e.getWarmup());
        v.setSubstitute(e.getSubstitute());
        v.setStopCondition(e.getStopCondition());
        v.setDemoUrl(e.getDemoUrl());
        v.setKeyPoints(e.getKeyPoints());
        v.setCommonMistakes(e.getCommonMistakes());
        v.setSource(e.getSource());
        v.setEnabled(e.getEnabled());
        return v;
    }
}
