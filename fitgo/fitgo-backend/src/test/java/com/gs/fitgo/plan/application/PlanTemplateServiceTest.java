package com.gs.fitgo.plan.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gs.fitgo.common.api.dto.PlanDraftDTO;
import com.gs.fitgo.common.api.dto.PlanWeekDTO;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.exception.ErrorCode;
import com.gs.fitgo.plan.domain.PlanTemplate;
import com.gs.fitgo.plan.repository.ExerciseMapper;
import com.gs.fitgo.plan.repository.PlanMapper;
import com.gs.fitgo.plan.repository.PlanTemplateMapper;
import com.gs.fitgo.plan.repository.ScheduleMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

/** 计划模板库：保存快照、列表、套用生成草稿、归属校验。 */
class PlanTemplateServiceTest {
    private PlanTemplateMapper templates;
    private PlanMapper plans;
    private PlanCommandService commands;
    private PlanTemplateService service;

    @BeforeEach
    void setUp() {
        templates = mock(PlanTemplateMapper.class);
        plans = mock(PlanMapper.class);
        commands = mock(PlanCommandService.class);
        service = new PlanTemplateService(templates, plans, mock(ScheduleMapper.class), mock(ExerciseMapper.class),
                commands, new ObjectMapper());
    }

    @Test
    void 保存编辑器里的周安排并出现在模板列表() {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("dayNo", 1);
        item.put("exerciseName", "深蹲");
        item.put("sets", 4);
        item.put("reps", 10);
        Map<String, Object> week = new LinkedHashMap<>();
        week.put("weekNo", 1);
        week.put("trainingDays", List.of(1, 3));
        week.put("items", List.of(item));

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", "增肌三练");
        body.put("note", "适合初级学员");
        body.put("totalWeeks", 4);
        body.put("weeks", List.of(week));

        Map<String, Object> out = service.save(1L, body);
        assertNotNull(out.get("templateId"));
        assertEquals("增肌三练", out.get("name"));
        assertEquals(4, out.get("totalWeeks"));
        assertEquals(2, out.get("weeklyDays"));

        ArgumentCaptor<PlanTemplate> cap = ArgumentCaptor.forClass(PlanTemplate.class);
        verify(templates).insert(cap.capture());
        PlanTemplate saved = cap.getValue();
        assertEquals(1L, saved.getCoachId());
        assertEquals("全身分化", saved.getSplitPattern());
        assertTrue(saved.getContentJson().contains("深蹲"));

        when(templates.selectList(any())).thenReturn(List.of(saved));
        List<Map<String, Object>> list = service.list(1L);
        assertEquals(1, list.size());
        assertEquals("增肌三练", list.get(0).get("name"));
        assertEquals(4, list.get(0).get("totalWeeks"));
    }

    @Test
    void 套用模板生成草稿且默认开局日期避开已被裁空的第1周() {
        PlanTemplate t = new PlanTemplate();
        t.setTemplateId(9L);
        t.setCoachId(1L);
        t.setName("增肌三练");
        t.setTotalWeeks(4);
        t.setWeeklyDays(1);
        t.setSplitPattern("全身分化");
        t.setContentJson("[{\"weekNo\":1,\"trainingDays\":[1],\"items\":[{\"dayNo\":1,\"exerciseName\":\"深蹲\",\"sets\":4,\"reps\":10,\"intensityPct\":70,\"restSec\":90}]}]");
        when(templates.selectById(9L)).thenReturn(t);
        when(commands.createDraft(anyLong(), any())).thenReturn(new LinkedHashMap<>(Map.of("planId", 888L, "versionNo", 2)));

        Map<String, Object> out = service.apply(1L, 9L, Map.of("relationId", 77L));

        ArgumentCaptor<PlanDraftDTO> cap = ArgumentCaptor.forClass(PlanDraftDTO.class);
        verify(commands).createDraft(eq(1L), cap.capture());
        PlanDraftDTO dto = cap.getValue();
        assertEquals(77L, dto.getRelationId());
        assertEquals(4, dto.getTotalWeeks());
        assertEquals(1, dto.getWeeks().size());
        assertEquals(1, dto.getWeeks().get(0).getTrainingDays().get(0));
        // 模板第 1 周只有周一：今天晚于周一则顺延到下周一，避免第 1 周被裁空
        LocalDate today = LocalDate.now();
        LocalDate expected = today.getDayOfWeek() == DayOfWeek.MONDAY
                ? today : today.with(DayOfWeek.MONDAY).plusWeeks(1);
        assertEquals(expected.toString(), dto.getStartDate());
        assertTrue(dto.getChangeSummary().contains("套用模板「增肌三练」"));
        assertEquals(888L, out.get("planId"));
        assertEquals(9L, out.get("templateId"));
        assertEquals("增肌三练", out.get("templateName"));
    }

    @Test
    void 套用和删除都只能操作自己的模板() {
        PlanTemplate t = new PlanTemplate();
        t.setTemplateId(9L);
        t.setCoachId(2L);
        t.setName("别人的模板");
        t.setContentJson("[]");
        when(templates.selectById(9L)).thenReturn(t);

        BizException e1 = assertThrows(BizException.class, () -> service.apply(1L, 9L, Map.of("relationId", 77L)));
        assertEquals(ErrorCode.FORBIDDEN_ROLE, e1.getErrorCode());
        BizException e2 = assertThrows(BizException.class, () -> service.delete(1L, 9L));
        assertEquals(ErrorCode.FORBIDDEN_ROLE, e2.getErrorCode());
        verify(commands, never()).createDraft(anyLong(), any());
        verify(templates, never()).deleteById(anyLong());
    }

    @Test
    void 套用模板时缺少学员或模板没有内容会被拒绝() {
        PlanTemplate t = new PlanTemplate();
        t.setTemplateId(9L);
        t.setCoachId(1L);
        t.setName("空模板");
        t.setTotalWeeks(4);
        t.setContentJson("[]");
        when(templates.selectById(9L)).thenReturn(t);

        assertThrows(BizException.class, () -> service.apply(1L, 9L, Map.of()));
        BizException e = assertThrows(BizException.class, () -> service.apply(1L, 9L, Map.of("relationId", 77L)));
        assertEquals(ErrorCode.STATE_CONFLICT, e.getErrorCode());
    }

    @Test
    void 保存模板必须填写名称与非空周安排() {
        assertThrows(BizException.class, () -> service.save(1L, Map.of("name", " ")));
        assertThrows(BizException.class, () -> service.save(1L, Map.of("name", "空", "weeks", List.of())));
    }
}
