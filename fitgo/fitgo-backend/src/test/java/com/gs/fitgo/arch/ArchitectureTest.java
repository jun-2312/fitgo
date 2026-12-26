package com.gs.fitgo.arch;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * 概要设计 3.1 三道防退化约束，构建期强制（批次 0 随脚手架提交，scripts/archunit-check.sh 调用）。
 * ① 每个业务模块只暴露 Application 层对外接口，禁止跨模块注入对方 Repository／Mapper；
 * ② 依赖方向单向（R1 ← R2 → R3 → R4 → R5 → R6），禁止反向与循环依赖；
 * ③ 每张表只由一个模块写入，其他模块只能通过接口读取（DDL COMMENT 为权威，代码侧检查 Mapper 归属）。
 * 附加：M-09 common 只依赖 M-01 auth。
 */
class ArchitectureTest {

    /** 依赖方向顺序：上游 → 下游。 */
    private static final String[] ORDER = {
            "auth", "profile", "relation", "plan", "checkin", "feedback", "review", "admin"
    };
    private static final String ROOT = "com.gs.fitgo";

    private static JavaClasses importClasses() {
        return new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_JARS)
                .importPackages(ROOT);
    }

    private static String[] otherPackages(String self, String layer) {
        List<String> out = new ArrayList<>();
        for (String m : ORDER) {
            if (!m.equals(self)) out.add(ROOT + "." + m + "." + layer + "..");
        }
        return out.toArray(new String[0]);
    }

    /** ① 禁止跨模块注入对方 Repository／Mapper。 */
    @Test
    void 禁止跨模块访问对方Repository() {
        JavaClasses classes = importClasses();
        for (String m : ORDER) {
            ArchRule rule = noClasses()
                    .that().resideInAPackage(ROOT + "." + m + "..")
                    .should().dependOnClassesThat().resideInAnyPackage(otherPackages(m, "repository"))
                    .because("约束①：业务模块只暴露 Application 层，禁止跨模块注入对方 Mapper");
            rule.check(classes);
        }
    }

    /** ② 依赖方向单向：上游模块不得依赖任何下游模块（反向依赖／循环依赖）。 */
    @Test
    void 依赖方向单向禁止反向与循环依赖() {
        JavaClasses classes = importClasses();
        for (int i = 0; i < ORDER.length; i++) {
            String upstream = ORDER[i];
            List<String> downstream = new ArrayList<>();
            for (int j = i + 1; j < ORDER.length; j++) {
                downstream.add(ROOT + "." + ORDER[j] + "..");
            }
            if (downstream.isEmpty()) continue;
            ArchRule rule = noClasses()
                    .that().resideInAPackage(ROOT + "." + upstream + "..")
                    .should().dependOnClassesThat().resideInAnyPackage(downstream.toArray(new String[0]))
                    .because("约束②：依赖只能沿 R1 ← R2 → R3 → R4 → R5 → R6 单向流动");
            rule.check(classes);
        }
    }

    /** ② 补充：领域实现不得跨模块外泄，跨模块只允许调用上游 Query 接口。 */
    @Test
    void 领域层不得跨模块外泄() {
        JavaClasses classes = importClasses();
        for (String m : ORDER) {
            ArchRule rule = noClasses()
                    .that().resideInAPackage(ROOT + "." + m + "..")
                    .should().dependOnClassesThat().resideInAnyPackage(otherPackages(m, "domain"))
                    .because("约束②：跨模块只允许调用上游 XxxQueryService，禁止依赖其领域实现；写入权归单一模块");
            rule.check(classes);
        }
    }

    /** ③ Mapper 归属：非本模块的类不得依赖 repository 层（每张表只由一个模块写入的代码侧近似）。 */
    @Test
    void 每张表只由一个模块写入() {
        JavaClasses classes = importClasses();
        for (String m : ORDER) {
            ArchRule rule = noClasses()
                    .that().resideOutsideOfPackage(ROOT + "." + m + "..")
                    .should().dependOnClassesThat().resideInAPackage(ROOT + "." + m + ".repository..")
                    .because("约束③：每张表只由一个模块写入，其他模块只能通过接口读取（DDL COMMENT 为权威）");
            rule.check(classes);
        }
    }

    /** 附加：M-09 common 只依赖 M-01 auth，不得依赖其余业务模块。 */
    @Test
    void common只依赖M01() {
        JavaClasses classes = importClasses();
        List<String> forbidden = new ArrayList<>();
        for (String m : ORDER) {
            if (!m.equals("auth")) forbidden.add(ROOT + "." + m + "..");
        }
        ArchRule rule = noClasses()
                .that().resideInAPackage(ROOT + ".common..")
                .should().dependOnClassesThat().resideInAnyPackage(forbidden.toArray(new String[0]))
                .because("概要设计 3.4：M-09 只依赖 M-01");
        rule.check(classes);
    }
}
