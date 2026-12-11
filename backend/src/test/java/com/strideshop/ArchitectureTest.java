package com.strideshop;

import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/**
 * Architecture rules from docs/04-architecture.md §4 and docs/14 §2. Each top-level package under
 * com.strideshop is a module; {@code shared} is the shared kernel. Inside a module, dependencies
 * point inwards: {@code web → application → domain ← infrastructure} (hexagonal / clean).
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

  /**
   * Layers inside every module (docs/14 §2, "Ai được phụ thuộc vào ai"). Ports live in {@code
   * application.port}, so infrastructure reaches application only to implement them. Layers that do
   * not exist yet (most modules only have a domain so far) are allowed to be empty.
   */
  @ArchTest
  static final ArchRule layersPointInwards =
      layeredArchitecture()
          .consideringOnlyDependenciesInLayers()
          .withOptionalLayers(true)
          .layer("Web")
          .definedBy(moduleLayer("web"))
          .layer("Application")
          .definedBy(moduleLayer("application"))
          .layer("Domain")
          .definedBy(moduleLayer("domain"))
          .layer("Infrastructure")
          .definedBy(moduleLayer("infrastructure"))
          .layer("Api")
          .definedBy(moduleLayer("api"))
          .whereLayer("Web")
          .mayNotBeAccessedByAnyLayer()
          .whereLayer("Infrastructure")
          .mayNotBeAccessedByAnyLayer()
          .whereLayer("Application")
          .mayOnlyBeAccessedByLayers("Web", "Infrastructure")
          .whereLayer("Domain")
          .mayOnlyBeAccessedByLayers("Application", "Infrastructure")
          .whereLayer("Api")
          .mayOnlyBeAccessedByLayers("Application", "Infrastructure");

  @ArchTest
  static final ArchRule noCycles =
      slices().matching("com.strideshop.(*)..").should().beFreeOfCycles();

  /**
   * Classes in {@code <module>.<layer>..} of a feature module; the shared kernel is not layered.
   */
  private static DescribedPredicate<JavaClass> moduleLayer(String layer) {
    return resideInAPackage("com.strideshop.*." + layer + "..")
        .and(DescribedPredicate.not(resideInAPackage("com.strideshop.shared..")));
  }
}
