package com.strideshop.catalog.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class CatalogValuesTest {

  @ParameterizedTest
  @CsvSource({
    "Samba OG Shoes, samba-og-shoes",
    "  ADIZERO   Evo SL 2  , adizero-evo-sl-2",
    "Giày chạy bộ Đường phố, giay-chay-bo-duong-pho",
    "Y-3 Stan Smith (SQ)!, y-3-stan-smith-sq"
  })
  void slugFromName(String name, String expected) {
    assertThat(Slug.fromName(name)).isEqualTo(new Slug(expected));
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "Has Space", "UPPER", "-leading", "trailing-", "double--dash"})
  void invalidSlug_isRejected(String value) {
    assertThatThrownBy(() -> new Slug(value)).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void nameWithoutLettersOrDigits_cannotBecomeSlug() {
    assertThatThrownBy(() -> Slug.fromName("!!!")).isInstanceOf(IllegalArgumentException.class);
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "kk3189", "KK 3189", "K"})
  void invalidArticleCode_isRejected(String value) {
    assertThatThrownBy(() -> new ArticleCode(value)).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void sizesSortByOrderNotLabel() {
    List<Size> sizes = new java.util.ArrayList<>(List.of(new Size("10", 100), new Size("9.5", 95)));
    java.util.Collections.sort(sizes);

    assertThat(sizes).extracting(Size::label).containsExactly("9.5", "10");
  }

  @Test
  void blankSizeLabel_isRejected() {
    assertThatThrownBy(() -> new Size(" ", 1)).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void productIdsAreUnique() {
    assertThat(ProductId.newId()).isNotEqualTo(ProductId.newId());
  }

  @Test
  void textValues_printAsTheirValue() {
    assertThat(new ArticleCode("B75806")).hasToString("B75806");
    assertThat(Slug.fromName("Samba OG")).hasToString("samba-og");
  }
}
