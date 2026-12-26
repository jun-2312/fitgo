package com.gs.fitgo.common.api.dto;

/** 学员打卡照片/视频时间轴条目，用于身体与训练档案页的前后对比。 */
public class PhotoTimelineItem {
    private Long recordId;
    private String date;
    private String time;
    private String exerciseName;
    private String mediaType;
    private String url;

    public Long getRecordId() { return recordId; }
    public void setRecordId(Long v) { this.recordId = v; }
    public String getDate() { return date; }
    public void setDate(String v) { this.date = v; }
    public String getTime() { return time; }
    public void setTime(String v) { this.time = v; }
    public String getExerciseName() { return exerciseName; }
    public void setExerciseName(String v) { this.exerciseName = v; }
    public String getMediaType() { return mediaType; }
    public void setMediaType(String v) { this.mediaType = v; }
    public String getUrl() { return url; }
    public void setUrl(String v) { this.url = v; }
}
