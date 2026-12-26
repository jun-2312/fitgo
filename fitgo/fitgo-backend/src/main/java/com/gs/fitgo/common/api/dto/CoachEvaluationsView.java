package com.gs.fitgo.common.api.dto;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 教练查看自己的评分与学员评价：均分 + 累计条数 + 最近评价明细。
 * 仅包含当前登录教练本人的数据，不暴露评价学员的手机号等敏感信息。
 */
public class CoachEvaluationsView {
    /** 平均分（1 位小数）；暂无评价时为 null。 */
    public BigDecimal avg;
    /** 累计评价条数（同一关系同一周期多次评价只算最新一条）。 */
    public int count;
    /** 最近评价明细（按评价时间倒序，最多 limit 条）。 */
    public List<Row> rows = new ArrayList<>();

    public BigDecimal getAvg() { return avg; }
    public void setAvg(BigDecimal avg) { this.avg = avg; }
    public int getCount() { return count; }
    public void setCount(int count) { this.count = count; }
    public List<Row> getRows() { return rows; }
    public void setRows(List<Row> rows) { this.rows = rows == null ? new ArrayList<>() : rows; }

    /** 单条评价明细。 */
    public static class Row {
        public Long evaluationId;
        public Integer score;
        public String content;
        public Integer cycleNo;
        /** 学员展示名（昵称或「学员 + 尾号」），不含手机号。 */
        public String studentName;
        /** 评价时间 yyyy-MM-dd HH:mm。 */
        public String evaluatedAt;

        public Long getEvaluationId() { return evaluationId; }
        public void setEvaluationId(Long evaluationId) { this.evaluationId = evaluationId; }
        public Integer getScore() { return score; }
        public void setScore(Integer score) { this.score = score; }
        public String getContent() { return content; }
        public void setContent(String content) { this.content = content; }
        public Integer getCycleNo() { return cycleNo; }
        public void setCycleNo(Integer cycleNo) { this.cycleNo = cycleNo; }
        public String getStudentName() { return studentName; }
        public void setStudentName(String studentName) { this.studentName = studentName; }
        public String getEvaluatedAt() { return evaluatedAt; }
        public void setEvaluatedAt(String evaluatedAt) { this.evaluatedAt = evaluatedAt; }
    }
}
