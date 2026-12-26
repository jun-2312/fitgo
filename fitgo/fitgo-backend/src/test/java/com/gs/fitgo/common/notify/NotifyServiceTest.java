package com.gs.fitgo.common.notify;

import com.gs.fitgo.common.api.dto.NotifyPageView;
import com.gs.fitgo.common.domain.Notification;
import com.gs.fitgo.common.repository.NotificationMapper;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** 站内消息游标分页 / 保留期清理（原实现固定 LIMIT 20 且只增不减）。 */
class NotifyServiceTest {

    private static Notification n(long id, long userId, boolean read, String content) {
        Notification x = new Notification();
        x.setNotificationId(id);
        x.setUserId(userId);
        x.setEventType("PLAN_DISPATCH");
        x.setContent(content);
        x.setCreatedAt(LocalDateTime.of(2026, 12, 20, 9, 0).plusMinutes(id));
        x.setReadAt(read ? LocalDateTime.now() : null);
        return x;
    }

    @Test
    void 分页多取一条判断hasMore并返回游标与全部未读数() {
        NotificationMapper mapper = mock(NotificationMapper.class);
        NotifyService svc = new NotifyService(mapper);
        when(mapper.selectList(any())).thenReturn(List.of(n(3, 7L, false, "c"), n(2, 7L, true, "b"), n(1, 7L, false, "a")));
        when(mapper.selectCount(any())).thenReturn(5L);

        NotifyPageView page = svc.page(7L, null, 2);

        assertEquals(2, page.getItems().size());
        assertEquals("3", page.getItems().get(0).getId());
        assertEquals("2", page.getItems().get(1).getId());
        assertTrue(page.isHasMore());
        assertEquals("2", page.getNextBeforeId(), "下一页游标应是本页最后一条的 ID");
        assertEquals(5, page.getUnread(), "未读数取全量未读，不是本页未读");
        verify(mapper).selectList(any());
    }

    @Test
    void 最后一页hasMore为false且无游标() {
        NotificationMapper mapper = mock(NotificationMapper.class);
        NotifyService svc = new NotifyService(mapper);
        when(mapper.selectList(any())).thenReturn(List.of(n(2, 7L, true, "b"), n(1, 7L, true, "a")));
        when(mapper.selectCount(any())).thenReturn(0L);

        NotifyPageView page = svc.page(7L, 3L, 20);

        assertEquals(2, page.getItems().size());
        assertFalse(page.isHasMore());
        assertNull(page.getNextBeforeId());
        assertEquals(0, page.getUnread());
    }

    @Test
    void 非法limit被钳制且未登录用户返回空页() {
        NotificationMapper mapper = mock(NotificationMapper.class);
        NotifyService svc = new NotifyService(mapper);

        NotifyPageView anon = svc.page(null, null, 20);
        assertTrue(anon.getItems().isEmpty());
        assertEquals(0, anon.getUnread());
        verifyNoInteractions(mapper);
    }

    @Test
    void 保留期清理按cutoff删除并返回条数() {
        NotificationMapper mapper = mock(NotificationMapper.class);
        NotifyService svc = new NotifyService(mapper);
        LocalDateTime cutoff = LocalDateTime.of(2026, 9, 1, 0, 0);
        when(mapper.delete(any())).thenReturn(17);

        assertEquals(17, svc.purgeOlderThan(cutoff));
        assertEquals(0, svc.purgeOlderThan(null));
        verify(mapper, times(1)).delete(any());
    }

    @Test
    void 清理任务按保留天数计算截止时间并调用清理() {
        NotifyService svc = mock(NotifyService.class);
        when(svc.purgeOlderThan(any())).thenReturn(0);
        NotifyCleanupJob job = new NotifyCleanupJob(svc, 90);

        job.cleanup();

        verify(svc).purgeOlderThan(any());
    }
}
