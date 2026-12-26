package com.gs.fitgo.common.api.dto;

import java.time.LocalDateTime;

/** 关系暂停区间：pauseEnd 为空表示当前仍在暂停中（RS_05）。 */
public class PauseIntervalView {
    private LocalDateTime pauseStart;
    private LocalDateTime pauseEnd;

    public PauseIntervalView() { }

    public PauseIntervalView(LocalDateTime pauseStart, LocalDateTime pauseEnd) {
        this.pauseStart = pauseStart;
        this.pauseEnd = pauseEnd;
    }

    public LocalDateTime getPauseStart() { return pauseStart; }
    public void setPauseStart(LocalDateTime v) { this.pauseStart = v; }
    public LocalDateTime getPauseEnd() { return pauseEnd; }
    public void setPauseEnd(LocalDateTime v) { this.pauseEnd = v; }
}
