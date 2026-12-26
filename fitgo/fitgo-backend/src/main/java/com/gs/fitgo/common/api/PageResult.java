package com.gs.fitgo.common.api;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;

import java.util.List;

/**
 * 统一分页响应：{ list, total, page, size }。
 * page 从 1 开始；各列表接口统一用 page/size 入参，避免 limit 截断后旧数据永远查不到。
 */
public class PageResult<T> {
    private List<T> list;
    private long total;
    private int page;
    private int size;

    public PageResult() { }

    public PageResult(List<T> list, long total, int page, int size) {
        this.list = list;
        this.total = total;
        this.page = page;
        this.size = size;
    }

    public static <T> PageResult<T> of(List<T> list, long total, int page, int size) {
        return new PageResult<>(list, total, page, size);
    }

    /** 总页数（至少 1 页，便于前端显示「第 1 / 1 页」）。 */
    public int getPages() {
        if (size <= 0) return 1;
        return (int) Math.max(1, (total + size - 1) / size);
    }

    public List<T> getList() { return list; }
    public void setList(List<T> v) { this.list = v; }
    @JsonSerialize(using = LongNumberSerializer.class)
    public long getTotal() { return total; }
    public void setTotal(long v) { this.total = v; }
    public int getPage() { return page; }
    public void setPage(int v) { this.page = v; }
    public int getSize() { return size; }
    public void setSize(int v) { this.size = v; }
}
