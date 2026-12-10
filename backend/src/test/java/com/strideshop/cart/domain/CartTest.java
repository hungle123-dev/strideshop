package com.strideshop.cart.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.strideshop.shared.domain.DomainException;
import com.strideshop.shared.domain.SkuId;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** FR-CART-01, FR-CART-02, FR-CART-04. */
class CartTest {

  private static final Instant NOW = Instant.parse("2026-12-10T10:00:00Z");
  private static final Instant LATER = NOW.plus(Duration.ofMinutes(5));

  private final SkuId a = SkuId.newId();
  private final SkuId b = SkuId.newId();

  private static String codeOf(Throwable e) {
    return ((DomainException) e).code();
  }

  @Nested
  class Creating {
    @Test
    void guestCart_isEmpty_withoutCustomer() {
      Cart cart = Cart.forGuest(NOW);

      assertThat(cart.id()).isNotNull();
      assertThat(cart.customerId()).isEmpty();
      assertThat(cart.isEmpty()).isTrue();
      assertThat(cart.totalQuantity()).isZero();
      assertThat(cart.updatedAt()).isEqualTo(NOW);
    }

    @Test
    void customerCart_knowsItsOwner() {
      UUID customer = UUID.randomUUID();

      assertThat(Cart.forCustomer(customer, NOW).customerId()).contains(customer);
    }
  }

  @Nested
  class Adding {
    @Test
    void newSku_addsLine_inInsertionOrder() {
      Cart cart = Cart.forGuest(NOW);

      cart.addItem(b, 1, LATER);
      cart.addItem(a, 2, LATER);

      assertThat(cart.lines()).containsExactly(new CartLine(b, 1), new CartLine(a, 2));
      assertThat(cart.totalQuantity()).isEqualTo(3);
      assertThat(cart.updatedAt()).isEqualTo(LATER);
    }

    @Test
    void sameSku_accumulates() {
      Cart cart = Cart.forGuest(NOW);

      cart.addItem(a, 2, NOW);
      cart.addItem(a, 3, NOW);

      assertThat(cart.lines()).containsExactly(new CartLine(a, 5));
      assertThat(cart.quantityOf(a)).isEqualTo(5);
    }

    @Test
    void exceedingFivePerSku_isRejected_andCartUnchanged() {
      Cart cart = Cart.forGuest(NOW);
      cart.addItem(a, 4, NOW);

      assertThatThrownBy(() -> cart.addItem(a, 2, LATER))
          .satisfies(e -> assertThat(codeOf(e)).isEqualTo("CART_LINE_LIMIT_EXCEEDED"));
      assertThat(cart.quantityOf(a)).isEqualTo(4);
      assertThat(cart.updatedAt()).isEqualTo(NOW);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void nonPositiveQuantity_isRejected(int qty) {
      Cart cart = Cart.forGuest(NOW);

      assertThatThrownBy(() -> cart.addItem(a, qty, NOW))
          .isInstanceOf(IllegalArgumentException.class);
      assertThat(cart.isEmpty()).isTrue();
    }

    @Test
    void skuIsRequired_soSizeMustBeChosen() {
      // A SKU is one colorway in one size: no SKU means no size picked (FR-CART-02).
      Cart cart = Cart.forGuest(NOW);

      assertThatThrownBy(() -> cart.addItem(null, 1, NOW)).isInstanceOf(NullPointerException.class);
    }
  }

  @Nested
  class Changing {
    @Test
    void changeQuantity_setsExactValue() {
      Cart cart = Cart.forGuest(NOW);
      cart.addItem(a, 1, NOW);

      cart.changeQuantity(a, 5, LATER);

      assertThat(cart.quantityOf(a)).isEqualTo(5);
      assertThat(cart.updatedAt()).isEqualTo(LATER);
    }

    @Test
    void changeQuantity_keepsLinePosition() {
      Cart cart = Cart.forGuest(NOW);
      cart.addItem(a, 1, NOW);
      cart.addItem(b, 1, NOW);

      cart.changeQuantity(a, 3, NOW);

      assertThat(cart.lines()).extracting(CartLine::skuId).containsExactly(a, b);
    }

    @Test
    void changeQuantity_validatesLimits() {
      Cart cart = Cart.forGuest(NOW);
      cart.addItem(a, 1, NOW);

      assertThatThrownBy(() -> cart.changeQuantity(a, 6, NOW))
          .satisfies(e -> assertThat(codeOf(e)).isEqualTo("CART_LINE_LIMIT_EXCEEDED"));
      assertThatThrownBy(() -> cart.changeQuantity(a, 0, NOW))
          .isInstanceOf(IllegalArgumentException.class);
      assertThat(cart.quantityOf(a)).isEqualTo(1);
    }

    @Test
    void changeQuantity_ofMissingSku_isNotFound() {
      Cart cart = Cart.forGuest(NOW);

      assertThatThrownBy(() -> cart.changeQuantity(a, 1, NOW))
          .satisfies(e -> assertThat(codeOf(e)).isEqualTo("CART_ITEM_NOT_FOUND"));
    }

    @Test
    void removeItem_isIdempotent() {
      Cart cart = Cart.forGuest(NOW);
      cart.addItem(a, 1, NOW);
      cart.addItem(b, 1, NOW);

      assertThat(cart.removeItem(a, LATER)).isTrue();
      assertThat(cart.removeItem(a, LATER)).isFalse();
      assertThat(cart.lines()).containsExactly(new CartLine(b, 1));
      assertThat(cart.quantityOf(a)).isZero();
    }

    @Test
    void clear_emptiesCart() {
      Cart cart = Cart.forGuest(NOW);
      cart.addItem(a, 2, NOW);

      cart.clear(LATER);

      assertThat(cart.isEmpty()).isTrue();
      assertThat(cart.updatedAt()).isEqualTo(LATER);
    }

    @Test
    void lines_areReadOnly() {
      Cart cart = Cart.forGuest(NOW);
      cart.addItem(a, 1, NOW);

      assertThatThrownBy(() -> cart.lines().clear())
          .isInstanceOf(UnsupportedOperationException.class);
    }
  }

  @Nested
  class Merging {
    @Test
    void guestLines_areAddedAndCappedAtFive() {
      Cart member = Cart.forCustomer(UUID.randomUUID(), NOW);
      member.addItem(a, 3, NOW);
      Cart guest = Cart.forGuest(NOW);
      guest.addItem(a, 4, NOW);
      guest.addItem(b, 2, NOW);

      var capped = member.mergeFrom(guest, LATER);

      assertThat(member.lines()).containsExactly(new CartLine(a, 5), new CartLine(b, 2));
      assertThat(capped).containsExactly(a);
      assertThat(member.updatedAt()).isEqualTo(LATER);
      assertThat(guest.totalQuantity()).isEqualTo(6); // the guest cart is left as is
    }

    @Test
    void mergingIntoItself_isRejected() {
      Cart cart = Cart.forGuest(NOW);

      assertThatThrownBy(() -> cart.mergeFrom(cart, NOW))
          .isInstanceOf(IllegalArgumentException.class);
    }
  }

  @Test
  void cartLine_validation() {
    assertThatThrownBy(() -> new CartLine(SkuId.newId(), 6))
        .satisfies(e -> assertThat(codeOf(e)).isEqualTo("CART_LINE_LIMIT_EXCEEDED"));
    assertThatThrownBy(() -> new CartLine(SkuId.newId(), 0))
        .isInstanceOf(IllegalArgumentException.class);
    assertThat(new CartId(UUID.randomUUID())).isNotEqualTo(CartId.newId());
  }

  /** Edge cases found by mutation testing (QA-01). */
  @Nested
  class Boundaries {
    @Test
    void isEmpty_isFalseOnceAnItemIsAdded() {
      Cart cart = Cart.forGuest(NOW);
      cart.addItem(a, 1, NOW);

      assertThat(cart.isEmpty()).isFalse();
    }

    @Test
    void negativeQuantity_onExistingLine_isRejected() {
      Cart cart = Cart.forGuest(NOW);
      cart.addItem(a, 3, NOW);

      assertThatThrownBy(() -> cart.addItem(a, -1, NOW))
          .isInstanceOf(IllegalArgumentException.class);
      assertThat(cart.quantityOf(a)).isEqualTo(3);
    }

    @Test
    void mergeReachingExactlyFive_isNotReportedAsCapped() {
      Cart member = Cart.forGuest(NOW);
      member.addItem(a, 2, NOW);
      Cart guest = Cart.forGuest(NOW);
      guest.addItem(a, 3, NOW);

      assertThat(member.mergeFrom(guest, NOW)).isEmpty();
      assertThat(member.quantityOf(a)).isEqualTo(5);
    }

    @Test
    void removeItem_touchesCart_onlyWhenSomethingWasRemoved() {
      Cart cart = Cart.forGuest(NOW);
      cart.addItem(a, 1, NOW);

      cart.removeItem(b, LATER);
      assertThat(cart.updatedAt()).isEqualTo(NOW);

      cart.removeItem(a, LATER);
      assertThat(cart.updatedAt()).isEqualTo(LATER);
    }
  }
}
