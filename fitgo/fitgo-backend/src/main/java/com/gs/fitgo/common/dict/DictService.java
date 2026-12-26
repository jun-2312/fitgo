package com.gs.fitgo.common.dict;

import com.gs.fitgo.common.annotation.GrantType;
import org.springframework.stereotype.Service;
import java.util.List;

/**
 * CMP-05 数据字典与配置。动作库、四类授权项字典、状态机与错误码枚举由本类与枚举类承载，
 * 不新增第 15 张表，保持 DT-01～DT-14 的 14 表口径。
 */
@Service
public class DictService {

    /** 动作库（init_data.sql 种子说明对应的运行期字典）。 */
    public static final List<String> EXERCISE_LIBRARY = List.of(
            "深蹲", "卧推", "硬拉", "肩上推举", "引体向上", "杠铃划船",
            "弓步蹲", "平板支撑", "卷腹", "高抬腿", "开合跳", "臀桥");

    /** 四类授权项字典：默认全关，逐项勾选、逐项同意文本、逐项单独提交。 */
    public static final List<GrantType> GRANT_TYPES = List.of(GrantType.values());

    /** 关系状态枚举 RS-01～RS-07（需求报告分析书口径，概要设计 C1 表述差异以此为准）。 */
    public static final List<String> RELATION_STATES = List.of(
            "RS_01", "RS_02", "RS_03", "RS_04", "RS_05", "RS_06", "RS_07");

    public List<String> exerciseLibrary() { return EXERCISE_LIBRARY; }
    public List<GrantType> grantTypes() { return GRANT_TYPES; }
    public List<String> relationStates() { return RELATION_STATES; }
}
