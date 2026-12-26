package com.gs.fitgo.common.api.dto;

/**
 * 报告里的一项指标卡：数值、算法说明、读法说明。
 * 「每一项都有解释」由后端统一下发，避免前端各页文案口径不一致。
 */
public class MetricView {

    /** executionRate / attendance / volume / rpe / coverage */
    public String key;
    public String label;
    /** 已格式化的展示值，如 "86%" / "15,655" / "7.4"。 */
    public String value;
    public String unit;
    /** 这一项怎么算出来的。 */
    public String explain;
    /** 这一项怎么读、要不要在意。 */
    public String note;
    /** good / normal / warn */
    public String tone;
    /** 0-100，用于进度条；无进度语义时为 null。 */
    public Integer percent;
    /** 分项明细（例如累计容量按肌群拆分）；无分项时为 null。 */
    public java.util.List<Part> parts;

    /** 指标卡的一个分项：label + value + unit，可带补充 note。 */
    public static class Part {
        public String label;
        public String value;
        public String unit;
        public String note;
        /** good / warn / normal，用于分项状态着色；可空。 */
        public String tone;

        public String getLabel() { return label; }
        public void setLabel(String label) { this.label = label; }
        public String getValue() { return value; }
        public void setValue(String value) { this.value = value; }
        public String getUnit() { return unit; }
        public void setUnit(String unit) { this.unit = unit; }
        public String getNote() { return note; }
        public void setNote(String note) { this.note = note; }
        public String getTone() { return tone; }
        public void setTone(String tone) { this.tone = tone; }
    }

    public java.util.List<Part> getParts() { return parts; }
    public void setParts(java.util.List<Part> parts) { this.parts = parts; }

    public String getKey() { return key; }
    public void setKey(String key) { this.key = key; }
    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }
    public String getValue() { return value; }
    public void setValue(String value) { this.value = value; }
    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }
    public String getExplain() { return explain; }
    public void setExplain(String explain) { this.explain = explain; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
    public String getTone() { return tone; }
    public void setTone(String tone) { this.tone = tone; }
    public Integer getPercent() { return percent; }
    public void setPercent(Integer percent) { this.percent = percent; }
}
