package com.gs.fitgo.common.config;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

/** 迁移脚本校验和：同一脚本必须得到稳定 SHA-256，用于发现「改了历史脚本但库没变」。 */
class SchemaMigrationRunnerTest {

    @Test
    void sha256与标准向量一致且编码稳定() throws Exception {
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
                SchemaMigrationRunner.sha256("abc".getBytes(StandardCharsets.UTF_8)));
        String first = SchemaMigrationRunner.sha256("中文迁移脚本".getBytes(StandardCharsets.UTF_8));
        String second = SchemaMigrationRunner.sha256("中文迁移脚本".getBytes(StandardCharsets.UTF_8));
        assertEquals(64, first.length());
        assertEquals(first, second);
        assertNotEquals(first, SchemaMigrationRunner.sha256("中文迁移脚本2".getBytes(StandardCharsets.UTF_8)));
    }
}
