package com.strideshop.identity.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

/** FR-ACC-01: what may be used as a password, before anybody hashes it. */
class RawPasswordTest {

    @Test
    void eightCharacters_isTheShortestAllowed() {
        assertThatCode(() -> new RawPassword("12ab56cd")).doesNotThrowAnyException();
        assertThatThrownBy(() -> new RawPassword("12ab56c"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void lengthCountsCharacters_notJavaChars() {
        // seven emoji are fourteen chars in Java, still only seven characters for a person
        assertThatThrownBy(() -> new RawPassword("🙂".repeat(7)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatCode(() -> new RawPassword("🙂".repeat(8))).doesNotThrowAnyException();
    }

    @Test
    void seventyTwoBytes_isTheLongestAllowed_becauseBCryptIgnoresTheRest() {
        assertThatCode(() -> new RawPassword("a".repeat(72))).doesNotThrowAnyException();
        assertThatThrownBy(() -> new RawPassword("a".repeat(73)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RawPassword("ế".repeat(25))) // 3 bytes each: 75
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void sameVietnamesePassword_typedOnTwoMachines_isEqual() {
        String composed = "Ti\u1EBFng Vi\u1EC7t";
        String decomposed = "Tie\u0302\u0301ng Vie\u0323\u0302t";
        assertThat(composed).isNotEqualTo(decomposed);

        assertThat(new RawPassword(decomposed)).isEqualTo(new RawPassword(composed));
    }

    @Test
    void spacesAreKept() {
        assertThat(new RawPassword("  eight  ").value()).isEqualTo("  eight  ");
    }

    @Test
    void neitherToStringNorTheError_showsThePassword() {
        assertThat(new RawPassword("hunter2hunter2")).hasToString("RawPassword[***]");
        assertThatThrownBy(() -> new RawPassword("hunter2"))
                .hasMessageNotContaining("hunter2")
                .hasMessageContaining("8");
        assertThatThrownBy(() -> new RawPassword(null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
