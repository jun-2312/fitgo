package com.gs.fitgo.common.api.dto;

import java.util.List;

/** 站内消息分页视图：按 notificationId 倒序游标翻页，并附带当前未读数供顶栏角标使用。 */
public class NotifyPageView {
    private List<NotifyView> items;
    /** 是否还有更早的消息；true 时用 nextBeforeId 请求下一页。 */
    private boolean hasMore;
    /** 本页最后一条消息的 id，作为下一页 beforeId；没有更多时为 null。 */
    private String nextBeforeId;
    /** 当前账号全部未读消息数（不是仅本页）。 */
    private int unread;

    public List<NotifyView> getItems() { return items; }
    public void setItems(List<NotifyView> v) { this.items = v; }
    public boolean isHasMore() { return hasMore; }
    public void setHasMore(boolean v) { this.hasMore = v; }
    public String getNextBeforeId() { return nextBeforeId; }
    public void setNextBeforeId(String v) { this.nextBeforeId = v; }
    public int getUnread() { return unread; }
    public void setUnread(int v) { this.unread = v; }
}
