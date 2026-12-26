package com.gs.fitgo.common.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.EncodedResource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Connection;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 数据库迁移自动化（轻量替代手工执行 scripts/db/*.sql）：
 * 启动时扫描 classpath:db/migration/V{n}__{描述}.sql，按版本号升序执行尚未应用的脚本，
 * 并把版本/描述/SHA-256 校验和/应用时间记入 t_schema_migration，避免换环境漂移。
 * 约束：已应用的脚本若被改动（校验和不一致）直接启动失败，防止「改了脚本但库没变」的静默偏差；
 * 新变更必须新增版本号更大的脚本，不能回头改历史脚本。
 */
@Component
public class SchemaMigrationRunner implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(SchemaMigrationRunner.class);
    private static final Pattern FILE_PATTERN = Pattern.compile("^(V(\\d+))__(.+)\\.sql$");

    private final JdbcTemplate jdbc;

    public SchemaMigrationRunner(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        jdbc.execute("CREATE TABLE IF NOT EXISTS t_schema_migration ("
                + "version VARCHAR(20) NOT NULL COMMENT '脚本版本，如 V1',"
                + "description VARCHAR(200) NOT NULL COMMENT '脚本描述',"
                + "checksum CHAR(64) NOT NULL COMMENT '脚本内容 SHA-256，防止改历史脚本',"
                + "applied_at DATETIME NOT NULL COMMENT '应用时间',"
                + "PRIMARY KEY (version)"
                + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='数据库迁移记录'");

        List<Migration> scripts = discover();
        Map<String, String> applied = appliedChecksums();
        int executed = 0;
        for (Migration m : scripts) {
            String old = applied.get(m.version);
            if (old != null) {
                if (!old.equals(m.checksum)) {
                    throw new IllegalStateException("已应用的迁移脚本 " + m.filename
                            + " 内容被修改（校验和不一致），请新增版本脚本而不是改历史脚本");
                }
                continue;
            }
            log.info("应用数据库迁移 {}（{}）", m.version, m.description);
            try (Connection conn = jdbc.getDataSource().getConnection()) {
                ScriptUtils.executeSqlScript(conn, new EncodedResource(m.resource, StandardCharsets.UTF_8));
            }
            jdbc.update("INSERT INTO t_schema_migration(version, description, checksum, applied_at) VALUES (?,?,?,?)",
                    m.version, m.description, m.checksum, LocalDateTime.now());
            executed++;
        }
        if (executed > 0) log.info("数据库迁移完成：本次应用 {} 个脚本，当前版本 {}",
                executed, scripts.isEmpty() ? "-" : scripts.get(scripts.size() - 1).version);
    }

    private List<Migration> discover() throws Exception {
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        Resource[] found = resolver.getResources("classpath*:db/migration/V*__*.sql");
        List<Migration> list = new ArrayList<>();
        for (Resource r : found) {
            String filename = r.getFilename();
            if (filename == null) continue;
            Matcher matcher = FILE_PATTERN.matcher(filename);
            if (!matcher.matches()) continue;
            byte[] bytes = r.getInputStream().readAllBytes();
            list.add(new Migration(matcher.group(1), Integer.parseInt(matcher.group(2)),
                    matcher.group(3).replace('_', ' '), sha256(bytes), filename, r));
        }
        list.sort(Comparator.comparingInt((Migration m) -> m.order).thenComparing(m -> m.version));
        return list;
    }

    private Map<String, String> appliedChecksums() {
        Map<String, String> out = new HashMap<>();
        jdbc.query("SELECT version, checksum FROM t_schema_migration",
                rs -> { out.put(rs.getString(1), rs.getString(2)); });
        return out;
    }

    static String sha256(byte[] bytes) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes);
        StringBuilder sb = new StringBuilder(digest.length * 2);
        for (byte b : digest) sb.append(String.format("%02x", b));
        return sb.toString();
    }

    private static final class Migration {
        final String version;
        final int order;
        final String description;
        final String checksum;
        final String filename;
        final Resource resource;

        Migration(String version, int order, String description, String checksum,
                  String filename, Resource resource) {
            this.version = version;
            this.order = order;
            this.description = description;
            this.checksum = checksum;
            this.filename = filename;
            this.resource = resource;
        }
    }
}
