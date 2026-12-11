package com.strideshop;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Proves {@link ArchitectureTest#layersPointInwards} catches what it should: the real code has
 * almost no outer layers yet, so a rule that silently matched nothing would also pass there.
 */
class LayeredArchitectureRuleTest {

  private static JavaClasses fixture(String module) {
    return new ClassFileImporter().importPackages("com.strideshop." + module);
  }

  @Test
  void correctlyLayeredModule_passes() {
    assertThatCode(() -> ArchitectureTest.layersPointInwards.check(fixture("fixturegood")))
        .doesNotThrowAnyException();
  }

  @ParameterizedTest(name = "{0}")
  @CsvSource({
    "fixturewebtoinfra,  Web",
    "fixturedomaintoapp, Domain",
    "fixturewebtodomain, Web",
  })
  void dependencyPointingOutwards_fails(String module, String offendingLayer) {
    assertThatThrownBy(() -> ArchitectureTest.layersPointInwards.check(fixture(module)))
        .isInstanceOf(AssertionError.class)
        .hasMessageContaining("com.strideshop." + module + "." + offendingLayer.toLowerCase());
  }
}
