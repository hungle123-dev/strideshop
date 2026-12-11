package com.strideshop;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;

/**
 * Luật kiến trúc (docs/14 §2). Mỗi package con của {@code com.strideshop} là một module, trừ {@code
 * common} dùng chung. Trong module: {@code infrastructure → application → domain}.
 */
class ArchitectureTest {

    private static final String BASE = "com.strideshop.";

    /** Thêm module mới vào đây. */
    private static final List<String> MODULES =
            List.of("catalog", "cart", "inventory", "ordering", "pricing");

    private static final JavaClasses CLASSES =
            new ClassFileImporter()
                    .withImportOption(new ImportOption.DoNotIncludeTests())
                    .importPackages("com.strideshop");

    @Test
    void domains_do_not_use_spring_or_jpa() {
        noClasses()
                .that()
                .resideInAPackage(BASE + "*.domain..")
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage("org.springframework..", "jakarta..")
                .check(CLASSES);
    }

    @Test
    void domains_do_not_depend_on_outer_layers() {
        for (String module : MODULES) {
            noClasses()
                    .that()
                    .resideInAPackage(BASE + module + ".domain..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAnyPackage(
                            BASE + module + ".application..", BASE + module + ".infrastructure..")
                    .allowEmptyShould(true)
                    .check(CLASSES);
        }
    }

    @Test
    void applications_do_not_depend_on_infrastructure() {
        for (String module : MODULES) {
            noClasses()
                    .that()
                    .resideInAPackage(BASE + module + ".application..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAnyPackage(BASE + "*.infrastructure..")
                    .allowEmptyShould(true)
                    .check(CLASSES);
        }
    }

    @Test
    void module_domains_stay_local() {
        for (String module : MODULES) {
            noClasses()
                    .that()
                    .resideInAPackage(BASE + module + ".domain..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAnyPackage(otherModules(module, ""))
                    .allowEmptyShould(true)
                    .check(CLASSES);
        }
    }

    @Test
    void cross_module_access_goes_through_application() {
        for (String module : MODULES) {
            noClasses()
                    .that()
                    .resideInAPackage(BASE + module + "..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAnyPackage(otherModules(module, ".domain..", ".infrastructure.."))
                    .allowEmptyShould(true)
                    .check(CLASSES);
        }
    }

    private static String[] otherModules(String module, String... suffixes) {
        Stream<String> others = MODULES.stream().filter(m -> !m.equals(module));
        if (suffixes.length == 1 && suffixes[0].isEmpty()) {
            return others.map(m -> BASE + m + "..").toArray(String[]::new);
        }
        return others.flatMap(m -> Stream.of(suffixes).map(s -> BASE + m + s))
                .toArray(String[]::new);
    }
}
