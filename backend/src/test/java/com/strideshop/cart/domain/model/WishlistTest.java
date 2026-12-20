package com.strideshop.cart.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class WishlistTest {
    @Test
    void mergingTwice_keepsOrderAndDistinguishesColours() {
        UUID owner = UUID.randomUUID();
        Wishlist list = Wishlist.builder().accountId(owner).colorwayCodes(List.of("EVO1")).build();
        assertThat(list.getId()).isEqualTo(owner);
        List<String> guest = List.of("EVO2", "EVO1", "EVO2");
        assertThat(list.merge(guest)).containsExactly("EVO2");
        assertThat(list.merge(guest)).isEmpty();
        assertThat(list.colorwayCodes()).containsExactly("EVO1", "EVO2");
        assertThat(list.remove("EVO1")).isTrue();
        assertThat(list.remove("EVO1")).isFalse();
        assertThat(list.colorwayCodes()).containsExactly("EVO2");
    }

    @Test
    void badInput_neverPartiallyChangesTheList() {
        Wishlist list =
                Wishlist.builder()
                        .accountId(UUID.randomUUID())
                        .colorwayCodes(List.of("EVO1"))
                        .build();

        assertThatThrownBy(() -> list.merge(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> list.merge(List.of("EVO2", " ")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> list.remove(null)).isInstanceOf(IllegalArgumentException.class);

        assertThat(list.colorwayCodes()).containsExactly("EVO1");
    }

    @Test
    void cannotChangeSavedCodesThroughTheView() {
        Wishlist list =
                Wishlist.builder().accountId(UUID.randomUUID()).colorwayCodes(List.of()).build();
        assertThatThrownBy(() -> list.colorwayCodes().add("EVO1"))
                .isInstanceOf(UnsupportedOperationException.class);
    }
}
