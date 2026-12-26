package com.gs.fitgo.checkin.application;

import com.gs.fitgo.common.api.dto.DailySetStat;
import com.gs.fitgo.common.api.dto.DashboardView;
import com.gs.fitgo.common.api.dto.ExerciseCurveView;
import com.gs.fitgo.common.api.dto.ExerciseProgressPoint;
import com.gs.fitgo.common.api.dto.LastPerformanceView;
import com.gs.fitgo.common.api.dto.MuscleSetStat;
import com.gs.fitgo.common.api.dto.PhotoTimelineItem;
import com.gs.fitgo.common.api.dto.SetRecordView;
import com.gs.fitgo.common.api.dto.SummaryView;
import com.gs.fitgo.common.api.dto.TrainingLoadView;
import java.time.LocalDate;
import java.util.List;

/** M-05 对外只读接口（M-06 / M-07 只注入本接口）。 */
public interface CheckinQueryService {
    SummaryView latest(Long studentId);
    List<SummaryView> recent(Long studentId, int days);
    DashboardView dashboard(Long studentId);
    List<SetRecordView> detail(Long studentId, String date);
    /** 窗口内按肌群的有效组汇总（RPE ≥ 6 才计为有效组）。日期区间含首尾两天。 */
    List<MuscleSetStat> muscleStats(Long studentId, LocalDate from, LocalDate to);
    /** 窗口内按天的组数/容量/RPE 合计；用于出勤格与整体指标。 */
    List<DailySetStat> dailyStats(Long studentId, LocalDate from, LocalDate to);
    /** 最近一次有效打卡日期（yyyy-MM-dd），无记录返回 null。低敏：只给日期，不含明细。 */
    String lastCheckinDate(Long studentId);

    /** 近 N 天按「日期 + 动作」的进步曲线（有效组 RPE ≥ 6）：最大重量、总容量、组数、最高次数。 */
    List<ExerciseProgressPoint> exerciseProgress(Long studentId, int days);

    /**
     * 成绩进步曲线：按「动作 + 日期」取当日最佳估算 1RM 组（Epley，仅 1~10 次且 RPE ≥ 6 的正式组），
     * 返回各动作的点序列、最佳成绩与进步幅度；窗口 days 夹紧到 14~180 天。
     */
    ExerciseCurveView exerciseCurve(Long studentId, int days);

    /** 上次成绩：每个动作最近一个训练日（早于今天）的逐组重量 × 次数，用于打卡页预填（最多 12 个动作）。 */
    List<LastPerformanceView> lastPerformance(Long studentId, List<String> exerciseNames);

    /** 学员打卡照片/视频时间轴（按时间倒序，带时效签名地址）；用于身体档案页前后对比。 */
    List<PhotoTimelineItem> photoTimeline(Long studentId, int limit);

    /** 训练时长与组间歇实测汇总（日期区间含首尾两天）；供阶段报告核对训练密度，不暴露明细。 */
    TrainingLoadView trainingLoad(Long studentId, LocalDate from, LocalDate to);
}
