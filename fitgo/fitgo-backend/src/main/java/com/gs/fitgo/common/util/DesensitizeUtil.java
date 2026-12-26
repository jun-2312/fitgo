package com.gs.fitgo.common.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** 脱敏工具（IDX-07 / NFR-P）：审计与后台查询一律脱敏；手机号摘要 SHA-256，不可逆。 */
public final class DesensitizeUtil {
    private DesensitizeUtil() {}

    public static String phone(String phone) {
        if (phone == null || phone.length() < 7) return "***";
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }

    /** 审计留痕值：截断 + 脱敏，禁止落入体测数值与打卡明细。 */
    public static String brief(String raw) {
        if (raw == null) return null;
        String v = raw.length() > 100 ? raw.substring(0, 100) : raw;
        return v.replaceAll("\\d{4,}", "****");
    }

    /** 手机号不可逆摘要，用于唯一性与登录匹配，与 init_data.sql 种子一致。 */
    public static String digest(String raw) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
