package com.strideshop.ordering.domain.model;

import static com.strideshop.ordering.domain.model.OrderFixtures.NOW;
import static com.strideshop.ordering.domain.model.OrderFixtures.newOrder;
import static com.strideshop.ordering.domain.model.OrderFixtures.place;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;

import org.junit.jupiter.api.Test;

/** M3 plan D-10: the browser that placed a guest order may view it for an hour. */
class OrderGuestAccessTest {

    private static final String HASH = "a".repeat(64);

    private final Order order = place(newOrder(PaymentMethod.COD), NOW);

    @Test
    void withoutAGrant_nobodyCanView() {
        assertThat(order.getAccessTokenHash()).isNull();
        assertThat(order.isViewableWith(HASH, NOW)).isFalse();
    }

    @Test
    void theGrantedHash_opensTheOrder_untilTheWindowEnds() {
        order.grantGuestAccess(HASH);

        assertThat(order.getAccessTokenHash()).isEqualTo(HASH);
        assertThat(order.isViewableWith(HASH, NOW)).isTrue();
        assertThat(order.isViewableWith(HASH, NOW.plus(Duration.ofMinutes(59)))).isTrue();
        assertThat(order.isViewableWith(HASH, NOW.plus(Order.GUEST_ACCESS_WINDOW).minusMillis(1)))
                .isTrue();
        assertThat(order.isViewableWith(HASH, NOW.plus(Order.GUEST_ACCESS_WINDOW))).isFalse();
        assertThat(Order.GUEST_ACCESS_WINDOW).isEqualTo(Duration.ofHours(1));
    }

    @Test
    void anotherHash_orNone_doesNotOpenIt() {
        order.grantGuestAccess(HASH);

        assertThat(order.isViewableWith("b".repeat(64), NOW)).isFalse();
        assertThat(order.isViewableWith("a".repeat(63), NOW)).isFalse();
        assertThat(order.isViewableWith(null, NOW)).isFalse();
    }

    @Test
    void blankHash_isRejected() {
        assertThatThrownBy(() -> order.grantGuestAccess(" "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("tokenHash");
    }
}
