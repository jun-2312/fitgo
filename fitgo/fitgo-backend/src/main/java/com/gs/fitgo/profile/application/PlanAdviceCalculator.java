package com.gs.fitgo.profile.application;

import com.gs.fitgo.common.api.dto.PlanAdviceDTO;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 计划参数建议规则（教练决策辅助）。全部规则可解释：每条结论都写入 reasons / cautions，
 * 教练看到的是「为什么这么建议」，而不是一个不可追问的数字。
 *
 * <p>规则依据：3~4 周累积 + 1 周减载的块状安排；减载以砍容量为主、强度只小幅回落
 * （同时大幅降容量与强度会导致刺激不足，恢复后反而掉力量）；块与块之间从块首重新起算，
 * 不做跨块线性叠加。关节限制只下调强度与块长并给出动作提示，不做医学判断。</p>
 */
@Component
public class PlanAdviceCalculator {

    /** 块与块之间的起点抬升（点）：不做跨块线性叠加。 */
    private static final BigDecimal BLOCK_GAIN = new BigDecimal("2.5");

    public PlanAdviceDTO calculate(Long studentId, String levelTag, Integer monthsRaw, Integer freqRaw,
                                   Map<String, String> joints, List<String> muscles,
                                   String bodyShape, Integer availableDays) {
        int months = monthsRaw == null ? 0 : Math.max(0, monthsRaw);
        int freq = freqRaw != null ? freqRaw : (availableDays == null ? 3 : availableDays);

        PlanAdviceDTO d = new PlanAdviceDTO();
        d.setStudentId(studentId);
        d.setLevelTag(levelTag);
        List<String> reasons = new ArrayList<>();
        List<String> cautions = new ArrayList<>();

        int block;
        BigDecimal step;
        BigDecimal drop = new BigDecimal("5");
        int setCut;
        if (months <= 0) {
            block = 6;
            step = new BigDecimal("1.5");
            setCut = 1;
            reasons.add("没有系统训练基础：动作模式与神经适应仍在建立期，前 6 周进步主要来自技术，先按 6 周一个块推进，块末再减载");
        } else if (months < 6) {
            block = 6;
            step = new BigDecimal("2");
            setCut = 1;
            reasons.add("系统训练不足 6 个月：恢复速度快、单次容量不高，6 周块即可，不必 4 周就打断");
        } else if (months < 24) {
            block = 4;
            step = new BigDecimal("2");
            setCut = 1;
            reasons.add("系统训练 " + months + " 个月：疲劳累积速度属中级，适合「多周累积 + 块末减载」推进，不必每周都加满");
        } else if (freq >= 4) {
            block = 3;
            step = new BigDecimal("2.5");
            setCut = 2;
            reasons.add("系统训练 " + months + " 个月且每周 " + freq + " 练：单周疲劳更集中，肌腱与神经先到位，块要更短，减载时组数直接减 2");
        } else {
            block = 4;
            step = new BigDecimal("2");
            setCut = 1;
            reasons.add("系统训练 " + months + " 个月但每周不足 4 练：总容量有限，仍按 4 周块推进");
        }

        int baseBlock = block;
        BigDecimal baseStep = step;
        for (Map.Entry<String, String> e : joints.entrySet()) {            boolean severe = "INJURY".equals(e.getValue()) || "POST_OP".equals(e.getValue());
            switch (e.getKey()) {
                case "KNEE" -> {
                    if (severe) {
                        block--;
                        cautions.add("膝（有诊断或术后）：深蹲类控制下蹲深度与总量，暂不做跳箱、跳绳、落地冲击类；腿举不锁死膝关节，可用髋主导动作替代");
                    } else {
                        cautions.add("膝偶有不适：热身充分，深蹲或箭步蹲出现疼痛立即减幅度或换动作，不硬顶");
                    }
                }
                case "LOW_BACK" -> {
                    if (severe) {
                        block--;
                        step = step.subtract(new BigDecimal("0.5"));
                        cautions.add("腰／下背（有诊断或术后）：硬拉、早安式、负重体前屈类控制或替换，避免脊柱轴向负荷叠加；优先核心稳定与髋铰链技术");
                    } else {
                        cautions.add("腰偶有不适：训练中保持脊柱中立，避免力竭状态下做髋铰链大重量");
                    }
                }
                case "SHOULDER" -> {
                    if (severe) cautions.add("肩（有诊断或术后）：过头推举与卧推控制幅度，引体／下拉注意握距，推类动作总量下调，先补肩袖与肩胛稳定");
                    else cautions.add("肩偶有不适：推举前充分活动肩关节，出现夹挤感即换中立握或降幅度");
                }
                case "ELBOW", "WRIST" -> {
                    if (severe) cautions.add("肘／腕（有诊断或术后）：直杆弯举、腕背伸负荷类动作换成曲杆或哑铃中立握，握力辅助带可用");
                    else cautions.add("肘／腕偶有不适：注意握法与腕位，避免手腕过度背伸承重");
                }
                case "HIP" -> cautions.add("髋：深蹲与硬拉的站距、脚尖角度按无痛范围调整，避免大幅度内旋");
                case "ANKLE" -> cautions.add("踝：深蹲垫片或举重鞋改善背屈受限，暂不做跳绳与快速变向");
                case "NECK" -> cautions.add("颈：避免负重耸肩与颈后推举，训练时保持视线中立");
                default -> { }
            }
        }
        if (block < 3) block = 3;
        if (step.compareTo(BigDecimal.ONE) < 0) step = BigDecimal.ONE;
        if (block != baseBlock) {
            reasons.add("关节情况较重，块长由 " + baseBlock + " 周缩短到 " + block
                    + " 周：让减载更早到来，避免在有旧伤的部位上继续叠加疲劳；具体动作替换仍由你按学员反馈定");
        }
        if (step.compareTo(baseStep) < 0) {
            reasons.add("下背有旧伤，每周递进由 " + baseStep + " 点降到 " + step
                    + " 点：加得慢一点，别让腰部在疲劳状态下承重");
        }
        reasons.add("最终按 " + block + " 周一个块：前 " + (block - 1) + " 周逐周递增强度，第 " + block
                + " 周减载；下一块从块首 +" + BLOCK_GAIN + " 点重新起算");

        if ("APPLE".equals(bodyShape)) {
            cautions.add("体型偏苹果型：腰腹脂肪主要由总热量与遗传决定，局部减脂不成立；按全身训练 + 核心稳定安排即可，不必额外堆腹部动作");
        } else if ("PEAR".equals(bodyShape)) {
            cautions.add("体型偏梨型：可适当偏重臀腿训练，但围度变化仍取决于总热量差，不建议只练下肢");
        } else if ("UNKNOWN".equals(bodyShape)) {
            cautions.add("体型未确定：不影响排课，可让学员对着镜子做正面／侧面自评后补填");
        }

        if (!muscles.isEmpty()) {
            reasons.add("目标肌群优先级：" + muscleNames(muscles)
                    + "；建议同一部位每周安排 2 次、单次 4~6 组，比一次堆 8~10 组更容易保证动作质量");
        }
        reasons.add("减载周只砍容量、强度小幅回落：容量与强度同时大降会让刺激不足，恢复后往往要重新爬坡，进度反而更慢");
        reasons.add("不按「每周固定 +2.5%」线性叠加：连加 8 周等于 +17.5%，多数人执行到第 5 周就走形了");

        d.setBlockWeeks(block);
        d.setWeeklyStepPct(step);
        d.setDeloadIntensityDrop(drop);
        d.setDeloadSetCut(setCut);
        d.setLevelBasis("系统训练 " + months + " 个月 · 每周 " + freq + " 练");
        d.setDeloadNote("减载周：组数 −" + setCut + "（不低于 2 组）、强度相对块首 −5 点、动作与频率不变、每组留 3~4 次余力；"
                + "有伤病的动作优先保质量，宁可少一组不降技术标准");
        d.setSuggestedTrainingDays(suggestDays(availableDays == null ? freq : availableDays));
        d.setReasons(reasons);
        d.setCautions(cautions);
        return d;
    }

    /** 训练日建议：优先隔天、把腿与推拉错开，避免连续两天同部位。 */
    private List<Integer> suggestDays(int days) {
        return switch (Math.max(1, Math.min(days, 6))) {
            case 1 -> List.of(3);
            case 2 -> List.of(1, 4);
            case 3 -> List.of(1, 3, 5);
            case 4 -> List.of(1, 2, 4, 6);
            case 5 -> List.of(1, 2, 4, 5, 6);
            default -> List.of(1, 2, 3, 4, 5, 6);
        };
    }

    private String muscleNames(List<String> codes) {
        List<String> out = new ArrayList<>();
        for (String c : codes) {
            out.add(switch (c) {
                case "CHEST" -> "胸";
                case "BACK" -> "背";
                case "SHOULDER" -> "肩";
                case "ARM" -> "手臂";
                case "CORE" -> "腹／核心";
                case "GLUTE" -> "臀";
                case "LEG" -> "腿";
                default -> c;
            });
        }
        return String.join("、", out);
    }
}
