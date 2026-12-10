package com.strideshop;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/**
 * Module boundary rules from docs/04-architecture.md §4. Each top-level package under
 * com.strideshop is a module; {@code shared} is the shared kernel.
 */
@AnalyzeClasses(packages = "com.strideshop", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

  /** Domain code is plain Java: no framework, no persistence annotations. */
  @ArchTest
  static final ArchRule domainIsFrameworkFree =
      noClasses()
          .that()
          .resideInAPackage("..domain..")
          .should()
          .dependOnClassesThat()
          .resideInAnyPackage("org.springframework..", "jakarta..", "javax.persistence..");

  /** A module may use another module only through its public {@code api} package. */
  @ArchTest
  static final ArchRule modulesOnlyTalkThroughApi =
      slices()
          .matching("com.strideshop.(*)..")
          .namingSlices("module $1")
          .should()
          .notDependOnEachOther()
          .ignoreDependency(
              com.tngtech.archunit.base.DescribedPredicate.alwaysTrue(),
              com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAnyPackage(
                  "com.strideshop.shared..", "com.strideshop.*.api.."));

  @ArchTest
  static final ArchRule noCycles =
      slices().matching("com.strideshop.(*)..").should().beFreeOfCycles();
}
