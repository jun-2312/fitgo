package com.gs.fitgo.plan.application;

import com.gs.fitgo.common.api.dto.ExerciseDTO;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.plan.domain.ExerciseDict;
import com.gs.fitgo.plan.repository.ExerciseDictMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** 动作字典：列表按 6 大肌群排序、自建动作归一肌群、同名去重、停用权限边界。 */
class ExerciseDictServiceImplTest {

    private ExerciseDictMapper mapper;
    private ExerciseDictServiceImpl service;

    @BeforeEach
    void setUp() {
        mapper = mock(ExerciseDictMapper.class);
        service = new ExerciseDictServiceImpl(mapper);
    }

    @Test
    void 列表按胸背腿肩臂核心顺序返回且带出默认参数() {
        ExerciseDict leg = row(1L, "深蹲", "腿", "BUILTIN", null);
        ExerciseDict chest = row(2L, "卧推", "胸", "BUILTIN", null);
        ExerciseDict core = row(3L, "死虫", "核心", "COACH", 88L);
        when(mapper.selectList(any())).thenReturn(new ArrayList<>(List.of(core, leg, chest)));

        List<ExerciseDTO.View> out = service.list(88L, null, null);

        assertEquals(3, out.size());
        assertEquals("卧推", out.get(0).getName());
        assertEquals("深蹲", out.get(1).getName());
        assertEquals("死虫", out.get(2).getName());
        assertEquals(4, out.get(0).getDefaultSets());
        assertEquals(72, out.get(0).getDefaultIntensityPct());
        assertEquals(new BigDecimal("8.0"), out.get(0).getDefaultRpe());
        assertEquals("COACH", out.get(2).getSource());
    }

    @Test
    void 学员视角不传教练时能拿到全部启用动作含教练自建() {
        ExerciseDict builtin = row(1L, "深蹲", "腿", "BUILTIN", null);
        ExerciseDict coachOwn = row(3L, "死虫", "核心", "COACH", 88L);
        when(mapper.selectList(any())).thenReturn(new ArrayList<>(List.of(builtin, coachOwn)));

        List<ExerciseDTO.View> out = service.list(null, null, null);

        assertEquals(2, out.size());
        assertTrue(out.stream().anyMatch(v -> "COACH".equals(v.getSource())),
                "学员按名称查动作时应能看到教练自建动作，否则计划里的自建动作拿不到要点与示范");
    }

    @Test
    void 创建自建动作时别名归一为规范肌群并补默认值() {
        when(mapper.selectCount(any())).thenReturn(0L);
        ExerciseDTO.Create dto = new ExerciseDTO.Create();
        dto.setName("绳索过顶臂屈伸");
        dto.setMuscleGroup("三头");   // 别名 → 臂
        dto.setSets(3);
        dto.setReps(12);
        dto.setIntensityPct(60);
        dto.setRestSec(60);
        dto.setRpe(new BigDecimal("7.5"));

        ExerciseDTO.View v = service.create(88L, dto);

        ArgumentCaptor<ExerciseDict> cap = ArgumentCaptor.forClass(ExerciseDict.class);
        verify(mapper).insert(cap.capture());
        ExerciseDict saved = cap.getValue();
        assertEquals("臂", saved.getMuscleGroup());
        assertEquals("COACH", saved.getSource());
        assertEquals(88L, saved.getOwnerCoachId());
        assertEquals(1, saved.getEnabled());
        assertNotNull(saved.getExerciseId());
        assertEquals("臂", v.getMuscleGroup());
        assertEquals(3, v.getDefaultSets());
        assertEquals(new BigDecimal("7.5"), v.getDefaultRpe());
    }

    @Test
    void 创建时名称重复或参数越界被拒() {
        when(mapper.selectCount(any())).thenReturn(1L);
        ExerciseDTO.Create dup = new ExerciseDTO.Create();
        dup.setName("深蹲");
        dup.setMuscleGroup("腿");
        BizException e1 = assertThrows(BizException.class, () -> service.create(88L, dup));
        assertEquals(ErrorCode.PARAM_INVALID, e1.getErrorCode());
        assertTrue(e1.getMessage().contains("同名动作"));

        when(mapper.selectCount(any())).thenReturn(0L);
        ExerciseDTO.Create badGroup = new ExerciseDTO.Create();
        badGroup.setName("奇怪动作");
        badGroup.setMuscleGroup("手臂前侧");
        BizException e2 = assertThrows(BizException.class, () -> service.create(88L, badGroup));
        assertTrue(e2.getMessage().contains("胸 / 背 / 腿 / 肩 / 臂 / 核心"));

        ExerciseDTO.Create badSets = new ExerciseDTO.Create();
        badSets.setName("空名组");
        badSets.setMuscleGroup("胸");
        badSets.setSets(99);
        BizException e3 = assertThrows(BizException.class, () -> service.create(88L, badSets));
        assertTrue(e3.getMessage().contains("组数"));

        ExerciseDTO.Create noName = new ExerciseDTO.Create();
        noName.setName("  ");
        noName.setMuscleGroup("胸");
        assertThrows(BizException.class, () -> service.create(88L, noName));
        verify(mapper, never()).insert(any(ExerciseDict.class));
    }

    @Test
    void 停用权限边界_内置只给管理员_自建只给本人() {
        ExerciseDict builtin = row(10L, "深蹲", "腿", "BUILTIN", null);
        when(mapper.selectById(10L)).thenReturn(builtin);
        BizException e1 = assertThrows(BizException.class, () -> service.disable(88L, "COACH", 10L));
        assertEquals(ErrorCode.FORBIDDEN_ROLE, e1.getErrorCode());
        service.disable(null, "ADMIN", 10L);
        assertEquals(0, builtin.getEnabled());
        verify(mapper, times(1)).updateById(builtin);

        ExerciseDict mine = row(11L, "我的动作", "胸", "COACH", 88L);
        when(mapper.selectById(11L)).thenReturn(mine);
        BizException e2 = assertThrows(BizException.class, () -> service.disable(99L, "COACH", 11L));
        assertEquals(ErrorCode.FORBIDDEN_ROLE, e2.getErrorCode());
        service.disable(88L, "COACH", 11L);
        assertEquals(0, mine.getEnabled());
    }

    private static ExerciseDict row(Long id, String name, String group, String source, Long owner) {
        ExerciseDict e = new ExerciseDict();
        e.setExerciseId(id);
        e.setName(name);
        e.setMuscleGroup(group);
        e.setDefaultSets(4);
        e.setDefaultReps(8);
        e.setDefaultIntensityPct(72);
        e.setDefaultRestSec(90);
        e.setDefaultRpe(new BigDecimal("8.0"));
        e.setWarmup("空杆 2 组");
        e.setSubstitute("哑铃卧推");
        e.setStopCondition("尖锐痛立即停止");
        e.setSource(source);
        e.setOwnerCoachId(owner);
        e.setEnabled(1);
        return e;
    }
}
