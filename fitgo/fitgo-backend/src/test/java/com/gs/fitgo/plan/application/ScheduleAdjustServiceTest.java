package com.gs.fitgo.plan.application;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisMapperBuilderAssistant;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.gs.fitgo.common.api.dto.RelationView;
import com.gs.fitgo.common.api.dto.ScheduleAdjustDTO;
import com.gs.fitgo.common.audit.AuditLogger;
import com.gs.fitgo.common.exception.BizException;
import com.gs.fitgo.common.notify.NotifyService;
import com.gs.fitgo.common.port.StudentDirectory;
import com.gs.fitgo.plan.domain.DailySchedule;
import com.gs.fitgo.plan.domain.ScheduleAdjust;
import com.gs.fitgo.plan.domain.TrainingPlan;
import com.gs.fitgo.plan.repository.PlanMapper;
import com.gs.fitgo.plan.repository.ScheduleAdjustMapper;
import com.gs.fitgo.plan.repository.ScheduleMapper;
import com.gs.fitgo.relation.application.RelationQueryService;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** 调休回归：学员申请 → 教练审批；训练日↔休息日单向改期、两日互换、拒绝与越权。 */
class ScheduleAdjustServiceTest {

    private static final long STUDENT = 7001L;
    private static final long COACH = 8001L;
    private static final long OTHER_COACH = 8002L;
    private static final long RELATION = 9001L;
    private static final long PLAN = 9101L;
    private static final LocalDate TOMORROW = LocalDate.now().plusDays(1);
    private static final LocalDate DAY2 = LocalDate.now().plusDays(2);
    private static final LocalDate DAY3 = LocalDate.now().plusDays(3);

    private ScheduleAdjustMapper adjusts;
    private ScheduleMapper schedules;
    private PlanMapper plans;
    private RelationQueryService relations;
    private NotifyService notify;
    private AuditLogger audit;
    private StudentDirectory students;
    private ScheduleAdjustServiceImpl service;
    private Map<Long, ScheduleAdjust> store;
    private List<DailySchedule> planRows;

    @BeforeAll
    static void initLambdaCache() {
        var assistant = new MybatisMapperBuilderAssistant(new MybatisConfiguration(), "com.gs.fitgo");
        TableInfoHelper.initTableInfo(assistant, DailySchedule.class);
        TableInfoHelper.initTableInfo(assistant, ScheduleAdjust.class);
        TableInfoHelper.initTableInfo(assistant, TrainingPlan.class);
        TableInfoHelper.initTableInfo(assistant, com.gs.fitgo.plan.domain.PlanExercise.class);
    }

    @BeforeEach
    void setUp() {
        adjusts = mock(ScheduleAdjustMapper.class);
        schedules = mock(ScheduleMapper.class);
        plans = mock(PlanMapper.class);
        relations = mock(RelationQueryService.class);
        notify = mock(NotifyService.class);
        audit = mock(AuditLogger.class);
        students = mock(StudentDirectory.class);
        when(students.displayName(STUDENT)).thenReturn("小龙");
        service = new ScheduleAdjustServiceImpl(adjusts, schedules, plans, relations, notify, audit, students);

        store = new LinkedHashMap<>();
        when(adjusts.insert(any(ScheduleAdjust.class))).thenAnswer(inv -> {
            ScheduleAdjust a = inv.getArgument(0);
            store.put(a.getAdjustId(), a);
            return 1;
        });
        when(adjusts.updateById(any(ScheduleAdjust.class))).thenAnswer(inv -> {
            ScheduleAdjust a = inv.getArgument(0);
            store.put(a.getAdjustId(), a);
            return 1;
        });
        when(adjusts.selectById(anyLong())).thenAnswer(inv -> store.get(inv.getArgument(0, Long.class)));
        when(adjusts.selectCount(any())).thenAnswer(inv -> (long) store.values().stream()
                .filter(a -> "PENDING".equals(a.getStatus())).count());

        RelationView r = new RelationView();
        r.setRelationId(RELATION);
        r.setStudentId(STUDENT);
        r.setCoachId(COACH);
        r.setRelationStatus("RS_04");
        r.setStudentName("小龙");
        when(relations.listByStudent(STUDENT)).thenReturn(List.of(r));
        when(relations.findById(RELATION)).thenReturn(r);
        when(relations.listByCoach(COACH)).thenReturn(List.of(r));

        TrainingPlan plan = new TrainingPlan();
        plan.setPlanId(PLAN);
        plan.setRelationId(RELATION);
        plan.setStatus("DISPATCHED");
        plan.setVersionNo(1);
        when(plans.selectOne(any())).thenReturn(plan);

        // 计划周期：TOMORROW ~ DAY3；TOMORROW 是训练日，DAY2 是休息日，DAY3 是训练日
        planRows = new ArrayList<>(List.of(
                row(101L, TOMORROW, "CONFIRMED", 0),
                row(102L, DAY3, "CONFIRMED", 0)));
        when(schedules.selectList(any())).thenAnswer(inv -> new ArrayList<>(planRows));
        when(schedules.updateById(any(DailySchedule.class))).thenAnswer(inv -> {
            DailySchedule s = inv.getArgument(0);
            planRows.removeIf(x -> x.getScheduleId().equals(s.getScheduleId()));
            planRows.add(s);
            return 1;
        });
    }

    @Test
    void 训练日调到休息日单向改期并保留动作归属() {
        ScheduleAdjustDTO.Apply apply = apply(TOMORROW, DAY2);
        ScheduleAdjustDTO.View pending = service.apply(STUDENT, apply);
        assertEquals("PENDING", pending.getStatus());
        assertEquals("8001", String.valueOf(pending.getCoachId()));
        verify(notify).pushTo(eq(COACH), eq("SCHEDULE_ADJUST"), contains("调到休息日"));

        ScheduleAdjustDTO.Review review = new ScheduleAdjustDTO.Review();
        review.setApprove(true);
        ScheduleAdjustDTO.View done = service.review(pending.getAdjustId(), COACH, review);
        assertEquals("APPROVED", done.getStatus());
        assertEquals("小龙", done.getStudentName());
        assertEquals(DAY2, planRows.stream().filter(s -> s.getScheduleId() == 101L).findFirst().orElseThrow().getTrainDate());
        assertEquals(1, planRows.stream().filter(s -> s.getScheduleId() == 101L).findFirst().orElseThrow().getPostponeCnt());
        assertEquals("POSTPONED", planRows.stream().filter(s -> s.getScheduleId() == 101L).findFirst().orElseThrow().getScheduleStatus());
        assertTrue(planRows.stream().noneMatch(s -> TOMORROW.equals(s.getTrainDate())));
        verify(notify).pushTo(eq(STUDENT), eq("SCHEDULE_ADJUST"), contains("单向改期"));
    }

    @Test
    void 休息日想提前练把两个训练日互换() {
        // 学员想明天（原休息日）练，把 TOMORROW 和 DAY3 对调：源=DAY3，目标=TOMORROW
        ScheduleAdjustDTO.View pending = service.apply(STUDENT, apply(DAY3, TOMORROW));
        ScheduleAdjustDTO.Review review = new ScheduleAdjustDTO.Review();
        review.setApprove(true);
        service.review(pending.getAdjustId(), COACH, review);

        DailySchedule a = planRows.stream().filter(s -> s.getScheduleId() == 101L).findFirst().orElseThrow();
        DailySchedule b = planRows.stream().filter(s -> s.getScheduleId() == 102L).findFirst().orElseThrow();
        assertEquals(DAY3, a.getTrainDate());
        assertEquals(TOMORROW, b.getTrainDate());
        assertEquals(1, a.getPostponeCnt());
        assertEquals(1, b.getPostponeCnt());
        verify(notify).pushTo(eq(STUDENT), eq("SCHEDULE_ADJUST"), contains("两日互换"));
    }

    @Test
    void 拒绝不改日课并记录原因() {
        ScheduleAdjustDTO.View pending = service.apply(STUDENT, apply(TOMORROW, DAY2));
        ScheduleAdjustDTO.Review review = new ScheduleAdjustDTO.Review();
        review.setApprove(false);
        review.setReason("明天有体测，建议照原计划休息");
        ScheduleAdjustDTO.View rejected = service.review(pending.getAdjustId(), COACH, review);
        assertEquals("REJECTED", rejected.getStatus());
        assertEquals("明天有体测，建议照原计划休息", rejected.getRejectReason());
        assertEquals(TOMORROW, planRows.get(0).getTrainDate());
        verify(schedules, never()).updateById(any());
    }

    @Test
    void 越权审批与重复申请被拦() {
        ScheduleAdjustDTO.View pending = service.apply(STUDENT, apply(TOMORROW, DAY2));
        ScheduleAdjustDTO.Review review = new ScheduleAdjustDTO.Review();
        review.setApprove(true);
        assertThrows(BizException.class, () -> service.review(pending.getAdjustId(), OTHER_COACH, review));

        BizException dup = assertThrows(BizException.class, () -> service.apply(STUDENT, apply(DAY3, DAY2)));
        assertTrue(dup.getMessage().contains("待审批"));

        service.cancel(pending.getAdjustId(), STUDENT);
        assertEquals("CANCELLED", store.get(pending.getAdjustId()).getStatus());
        assertNotNull(service.apply(STUDENT, apply(DAY3, DAY2)));
    }

    @Test
    void 过去日期与已打卡日期不可调休() {
        assertThrows(BizException.class, () -> service.apply(STUDENT, apply(LocalDate.now().minusDays(1), DAY2)));
        planRows.get(0).setScheduleStatus("DONE");
        BizException done = assertThrows(BizException.class,
                () -> service.apply(STUDENT, apply(TOMORROW, DAY2)));
        assertTrue(done.getMessage().contains("已完成打卡"));
        planRows.get(0).setScheduleStatus("CONFIRMED");
        BizException rest = assertThrows(BizException.class,
                () -> service.apply(STUDENT, apply(DAY2, DAY3)));
        assertTrue(rest.getMessage().contains("休息日"));
    }

    @Test
    void 今天临时请假未打卡可调到未来并由教练审批生效() {
        planRows.add(0, row(100L, LocalDate.now(), "CONFIRMED", 0));
        ScheduleAdjustDTO.View pending = service.apply(STUDENT, apply(LocalDate.now(), DAY2));
        assertEquals("PENDING", pending.getStatus());
        verify(notify).pushTo(eq(COACH), eq("SCHEDULE_ADJUST"), contains("当天临时请假"));

        ScheduleAdjustDTO.Review review = new ScheduleAdjustDTO.Review();
        review.setApprove(true);
        assertEquals("APPROVED", service.review(pending.getAdjustId(), COACH, review).getStatus());
        DailySchedule moved = planRows.stream().filter(s -> s.getScheduleId() == 100L).findFirst().orElseThrow();
        assertEquals(DAY2, moved.getTrainDate());
        assertEquals("POSTPONED", moved.getScheduleStatus());
        assertTrue(planRows.stream().noneMatch(s -> LocalDate.now().equals(s.getTrainDate())));
    }

    @Test
    void 今天休息日可把未来训练日提前到今天由教练审批生效() {
        // 计划周期覆盖今天，但今天没有日课（休息日）
        planRows.add(0, row(99L, LocalDate.now().minusDays(1), "DONE", 0));
        BizException past = assertThrows(BizException.class,
                () -> service.apply(STUDENT, apply(DAY3, LocalDate.now().minusDays(1))));
        assertTrue(past.getMessage().contains("不能早于今天"));

        ScheduleAdjustDTO.View pending = service.apply(STUDENT, apply(DAY3, LocalDate.now()));
        assertEquals("PENDING", pending.getStatus());
        verify(notify).pushTo(eq(COACH), eq("SCHEDULE_ADJUST"), contains("今天加练"));

        ScheduleAdjustDTO.Review review = new ScheduleAdjustDTO.Review();
        review.setApprove(true);
        assertEquals("APPROVED", service.review(pending.getAdjustId(), COACH, review).getStatus());
        DailySchedule moved = planRows.stream().filter(s -> s.getScheduleId() == 102L).findFirst().orElseThrow();
        assertEquals(LocalDate.now(), moved.getTrainDate());
        assertEquals("POSTPONED", moved.getScheduleStatus());
        assertTrue(planRows.stream().noneMatch(s -> DAY3.equals(s.getTrainDate())));
    }

    @Test
    void 日期边界与当天已打卡不可调() {
        planRows.add(0, row(100L, LocalDate.now(), "CONFIRMED", 0));
        BizException same = assertThrows(BizException.class,
                () -> service.apply(STUDENT, apply(LocalDate.now(), LocalDate.now())));
        assertTrue(same.getMessage().contains("不能是同一天"));
        BizException pastFrom = assertThrows(BizException.class,
                () -> service.apply(STUDENT, apply(LocalDate.now().minusDays(1), DAY2)));
        assertTrue(pastFrom.getMessage().contains("已过去"));
        BizException pastTo = assertThrows(BizException.class,
                () -> service.apply(STUDENT, apply(DAY3, LocalDate.now().minusDays(1))));
        assertTrue(pastTo.getMessage().contains("不能早于今天"));
        planRows.stream().filter(s -> s.getScheduleId() == 100L).findFirst().orElseThrow().setScheduleStatus("DONE");
        BizException done = assertThrows(BizException.class,
                () -> service.apply(STUDENT, apply(LocalDate.now(), DAY2)));
        assertTrue(done.getMessage().contains("已完成打卡"));
    }

    @Test
    void 教练端调休列表与审批结果返回学员姓名而非编号() {
        service.apply(STUDENT, apply(TOMORROW, DAY2));
        ScheduleAdjust saved = store.values().iterator().next();
        when(adjusts.selectList(any())).thenReturn(List.of(saved));
        List<ScheduleAdjustDTO.View> list = service.listForCoach(COACH);
        assertEquals(1, list.size());
        assertEquals("小龙", list.get(0).getStudentName());

        ScheduleAdjustDTO.Review review = new ScheduleAdjustDTO.Review();
        review.setApprove(true);
        assertEquals("小龙", service.review(saved.getAdjustId(), COACH, review).getStudentName());
    }

    private static ScheduleAdjustDTO.Apply apply(LocalDate from, LocalDate to) {
        ScheduleAdjustDTO.Apply a = new ScheduleAdjustDTO.Apply();
        a.setFromDate(from);
        a.setToDate(to);
        a.setReason("临时有事");
        return a;
    }

    private static DailySchedule row(long id, LocalDate date, String status, int postpone) {
        DailySchedule s = new DailySchedule();
        s.setScheduleId(id);
        s.setPlanId(PLAN);
        s.setTrainDate(date);
        s.setWeekNo(1);
        s.setDayNo(date.getDayOfWeek().getValue());
        s.setScheduleStatus(status);
        s.setPostponeCnt(postpone);
        return s;
    }
}
