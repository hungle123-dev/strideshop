package com.strideshop;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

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
            List.of(
                    "catalog",
                    "cart",
                    "customer",
                    "identity",
                    "inventory",
                    "notification",
                    "ordering",
                    "payment",
                    "pricing",
                    "search");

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
    void applications_use_other_modules_only_through_their_application() {
        for (String module : MODULES) {
            noClasses()
                    .that()
                    .resideInAPackage(BASE + module + ".application..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAnyPackage(otherModules(module, ".domain", ".infrastructure"))
                    .allowEmptyShould(true)
                    .check(CLASSES);
        }
    }

    /** Listener ở infrastructure được nghe {@code domain.event} của module khác, không hơn. */
    @Test
    void infrastructure_may_listen_to_other_modules_domain_events_only() {
        for (String module : MODULES) {
            noClasses()
                    .that()
                    .resideInAPackage(BASE + module + ".infrastructure..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAnyPackage(
                            otherModules(
                                    module,
                                    ".domain.model",
                                    ".domain.exception",
                                    ".domain.service",
                                    ".infrastructure"))
                    .allowEmptyShould(true)
                    .check(CLASSES);
        }
    }

    /**
     * NFR-MAINT-01: không có vòng phụ thuộc giữa các package con (module, {@code common}, {@code
     * devseed}). Module cần phản ứng với module mà nó đang gọi thì nghe event của <b>chính nó</b>
     * rồi gọi sang, không để module kia nghe ngược lại (docs/03 §1).
     */
    @Test
    void modules_have_no_dependency_cycles() {
        slices().matching(BASE + "(*)..").should().beFreeOfCycles().check(CLASSES);
    }

    /** {@code common} là nền dùng chung: không biết tới module nghiệp vụ nào. */
    @Test
    void common_does_not_depend_on_modules() {
        noClasses()
                .that()
                .resideInAPackage(BASE + "common..")
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage(
                        Stream.concat(MODULES.stream(), Stream.of("devseed"))
                                .map(m -> BASE + m + "..")
                                .toArray(String[]::new))
                .check(CLASSES);
    }

    private static String[] otherModules(String module, String... layers) {
        return MODULES.stream()
                .filter(m -> !m.equals(module))
                .flatMap(m -> Stream.of(layers).map(layer -> BASE + m + layer + ".."))
                .toArray(String[]::new);
    }
}
