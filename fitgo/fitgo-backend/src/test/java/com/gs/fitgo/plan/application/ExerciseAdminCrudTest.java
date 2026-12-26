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
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** 管理端动作库维护：新建/编辑/启停、同名与参数校验、停用可见但不下发。 */
class ExerciseAdminCrudTest {

    private ExerciseDictMapper mapper;
    private ExerciseDictServiceImpl service;

    @BeforeEach
    void setUp() {
        mapper = mock(ExerciseDictMapper.class);
        service = new ExerciseDictServiceImpl(mapper);
    }

    private ExerciseDTO.Create dto(String name, String group) {
        ExerciseDTO.Create d = new ExerciseDTO.Create();
        d.setName(name);
        d.setMuscleGroup(group);
        d.setEquipment("杠铃");
        d.setSets(4);
        d.setReps(8);
        d.setIntensityPct(70);
        d.setRestSec(120);
        d.setRpe(new BigDecimal("8.0"));
        return d;
    }

    @Test
    void 管理员新建动作落为内置启用并填充默认参数() {
        when(mapper.selectCount(any())).thenReturn(0L);
        ExerciseDTO.View v = service.adminCreate(dto("站姿提踵", "腿"));

        ArgumentCaptor<ExerciseDict> saved = ArgumentCaptor.forClass(ExerciseDict.class);
        verify(mapper).insert(saved.capture());
        ExerciseDict e = saved.getValue();
        assertEquals("站姿提踵", e.getName());
        assertEquals("腿", e.getMuscleGroup());
        assertEquals("BUILTIN", e.getSource());
        assertNull(e.getOwnerCoachId());
        assertEquals(1, e.getEnabled());
        assertEquals(4, e.getDefaultSets());
        assertEquals(0, new BigDecimal("8.0").compareTo(e.getDefaultRpe()));
        assertEquals("站姿提踵", v.getName());
        assertEquals(1, v.getEnabled());
    }

    @Test
    void 管理员新建与已有动作同名被拒绝() {
        when(mapper.selectCount(any())).thenReturn(1L);
        BizException e = assertThrows(BizException.class,
                () -> service.adminCreate(dto("卧推", "胸")));
        assertEquals(ErrorCode.PARAM_INVALID, e.getErrorCode());
        verify(mapper, never()).insert(any(ExerciseDict.class));
    }

    @Test
    void 管理员编辑可改名称参数但同名冲突被拒绝且不改库() {
        ExerciseDict existing = new ExerciseDict();
        existing.setExerciseId(2001L);
        existing.setName("卧推");
        existing.setMuscleGroup("胸");
        existing.setSource("BUILTIN");
        existing.setEnabled(1);
        when(mapper.selectById(2001L)).thenReturn(existing);

        when(mapper.selectCount(any())).thenReturn(1L);
        assertThrows(BizException.class, () -> service.adminUpdate(2001L, dto("深蹲", "腿")));
        verify(mapper, never()).updateById(any(ExerciseDict.class));

        when(mapper.selectCount(any())).thenReturn(0L);
        ExerciseDTO.View v = service.adminUpdate(2001L, dto("卧推（改）", "胸"));
        assertEquals("卧推（改）", v.getName());
        assertEquals("胸", v.getMuscleGroup());
        verify(mapper).updateById(existing);
    }

    @Test
    void 管理员启停动作且不存在时返回参数错误() {
        ExerciseDict e = new ExerciseDict();
        e.setExerciseId(2002L);
        e.setName("上斜哑铃卧推");
        e.setEnabled(1);
        when(mapper.selectById(2002L)).thenReturn(e);

        ExerciseDTO.View off = service.setEnabled(2002L, false);
        assertEquals(0, off.getEnabled());
        ExerciseDTO.View on = service.setEnabled(2002L, true);
        assertEquals(1, on.getEnabled());
        verify(mapper, times(2)).updateById(e);

        when(mapper.selectById(999L)).thenReturn(null);
        BizException ex = assertThrows(BizException.class, () -> service.setEnabled(999L, true));
        assertEquals(ErrorCode.PARAM_INVALID, ex.getErrorCode());
    }

    @Test
    void 管理端列表包含停用项并返回启用状态字段() {
        ExerciseDict enabled = new ExerciseDict();
        enabled.setExerciseId(1L);
        enabled.setName("深蹲");
        enabled.setMuscleGroup("腿");
        enabled.setEnabled(1);
        ExerciseDict disabled = new ExerciseDict();
        disabled.setExerciseId(2L);
        disabled.setName("腿举");
        disabled.setMuscleGroup("腿");
        disabled.setEnabled(0);
        when(mapper.selectList(any())).thenReturn(List.of(enabled, disabled));

        List<ExerciseDTO.View> rows = service.adminList(null, null, null);
        assertEquals(2, rows.size());
        assertEquals(1, rows.get(0).getEnabled());
        assertEquals(0, rows.get(1).getEnabled());
    }

    @Test
    void 管理端列表肌群别名归一且非法肌群被拒绝() {
        when(mapper.selectList(any())).thenReturn(List.of());
        service.adminList("胸肌", null, 1);
        BizException e = assertThrows(BizException.class, () -> service.adminList("不存在肌群", null, null));
        assertEquals(ErrorCode.PARAM_INVALID, e.getErrorCode());
    }

    @Test
    void 新建动作默认参数越界被拒绝() {
        ExerciseDTO.Create d = dto("测试动作", "背");
        d.setSets(99);
        BizException e = assertThrows(BizException.class, () -> service.adminCreate(d));
        assertEquals(ErrorCode.PARAM_INVALID, e.getErrorCode());
        verify(mapper, never()).insert(any(ExerciseDict.class));
    }
}
