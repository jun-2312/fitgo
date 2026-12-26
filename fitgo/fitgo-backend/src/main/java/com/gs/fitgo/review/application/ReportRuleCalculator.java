package com.gs.fitgo.review.application;

import com.gs.fitgo.common.api.dto.ProfileDTO;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 阶段报告参考区间的个性化推导。
 *
 * <p>原实现把「大肌群 10–20、小肌群 8–15」当所有人同一把尺子，导致初学、减脂、有关节限制的学员
 * 拿到同一条判定（例如「差 7.5 组/周」），容易被当成医学式结论。这里做三件事：
 * <ol>
 *   <li>以群体基准区间为起点（剂量-反应研究的落点，不是达标线）；</li>
 *   <li>按训练水平、目标倾向、关节限制逐项调整，并把每一步调整写成可读的依据；</li>
 *   <li>给出「样本是否足够下判定」的门槛，不足时不出判定，只提示继续积累。</li>
 * </ol>
 * 所有调整都是保守的启发式，产品上定位为「起步参考」，最终以教练判断为准。
 */
public final class ReportRuleCalculator {

    /** 单个肌群的判定区间与推导依据。 */
    public record Rule(int min, int max, String basis) {}

    /** 下判定所需的窗口内最少有效组数／最少训练日：少于此不出结论。 */
    public static final int MIN_SETS_TO_JUDGE = 8;
    public static final int MIN_DAYS_TO_JUDGE = 4;

    private static final Map<String, String> JOINT_LABEL = Map.of(
            "KNEE", "膝", "LOW_BACK", "腰", "SHOULDER", "肩",
            "ELBOW", "肘", "WRIST", "腕", "HIP", "髋", "ANKLE", "踝", "NECK", "颈");

    private ReportRuleCalculator() {}

    /** 是否具备下判定的样本量。 */
    public static boolean canJudge(int setsDone, int trainDays) {
        return setsDone >= MIN_SETS_TO_JUDGE && trainDays >= MIN_DAYS_TO_JUDGE;
    }

    /**
     * 按学员画像推导该肌群的周组数参考区间。
     *
     * @param muscle 归一化后的肌群（胸/背/腿/肩/臂/核心）
     * @param p      画像，可为 null（无画像时退回群体基准）
     */
    public static Rule ruleFor(String muscle, ProfileDTO p) {
        boolean small = "肩".equals(muscle) || "臂".equals(muscle) || "核心".equals(muscle);
        int min = small ? 8 : 10;
        int max = small ? 15 : 20;
        List<String> steps = new ArrayList<>();
        steps.add((small ? "小肌群基准 8–15" : "大肌群基准 10–20"));

        if (p != null) {
            // 训练水平：初学先给更低起点；高级才允许取到上限
            String level = p.getLevelTag();
            if ("初级".equals(level)) {
                min -= 3;
                max -= 5;
                steps.add("初学（训练 < 6 个月）下限 −3、上限 −5");
            } else if ("高级".equals(level)) {
                min += 2;
                max += 2;
                steps.add("长期训练基础，上下限各 +2");
            } else if ("中级".equals(level)) {
                steps.add("中级按基准");
            } else {
                steps.add("画像未填训练基础，按基准");
            }

            // 目标倾向：减脂期以维持为主，体能/习惯养成不追求高组数
            String goal = p.getGoalTendency();
            if ("减脂".equals(goal)) {
                min -= 1;
                max -= 3;
                steps.add("目标减脂，减脂期以维持肌肉量为先，上限 −3");
            } else if ("体能提升".equals(goal) || "体能".equals(goal) || "习惯养成".equals(goal)) {
                // 画像写入的目标倾向是「体能提升」（ProfileCommandServiceImpl.goalTendency），
                // 旧代码只判断「体能」导致这一档学员的下限调整被静默跳过。兼容旧值「体能」。
                min -= 2;
                steps.add("目标为体能提升/习惯养成，下限 −2");
            }

            // 关节限制：只下调相关肌群，不因为膝/腰问题压低上肢
            Map<String, String> joints = p.getJointFlags();
            if (joints != null && !joints.isEmpty()) {
                boolean knee = isSerious(joints.get("KNEE"));
                boolean back = isSerious(joints.get("LOW_BACK"));
                if (knee && ("腿".equals(muscle) || "核心".equals(muscle))) {
                    min -= 2;
                    max -= 4;
                    steps.add("膝" + jointWord(joints.get("KNEE")) + "，下肢与核心上限 −4");
                }
                if (back && ("背".equals(muscle) || "腿".equals(muscle))) {
                    min -= 2;
                    max -= 3;
                    steps.add("腰" + jointWord(joints.get("LOW_BACK")) + "，背/腿上限 −3");
                }
            }
        }

        // 下限不低于 4，且至少保留 3 组的判定带宽
        min = Math.max(4, min);
        max = Math.max(min + 3, max);
        return new Rule(min, max, String.join("；", steps));
    }

    private static boolean isSerious(String level) {
        return "INJURY".equals(level) || "POST_OP".equals(level);
    }

    private static String jointWord(String level) {
        if ("INJURY".equals(level)) return "关节有伤";
        if ("POST_OP".equals(level)) return "术后";
        if ("MILD".equals(level)) return "轻度不适";
        return "限制";
    }

    /** 关节标记的人话，用于报告声明。 */
    public static String jointLabel(String key) {
        return JOINT_LABEL.getOrDefault(key, key);
    }
}
