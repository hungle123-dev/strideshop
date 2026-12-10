package com.strideshop;

import static org.assertj.core.api.Assertions.assertThat;

import com.strideshop.ordering.domain.NewOrder;
import com.strideshop.ordering.domain.Order;
import com.strideshop.ordering.domain.OrderCharges;
import com.strideshop.ordering.domain.OrderId;
import com.strideshop.ordering.domain.OrderLine;
import com.strideshop.ordering.domain.OrderNumber;
import com.strideshop.ordering.domain.OrderStatus;
import com.strideshop.ordering.domain.PaymentMethod;
import com.strideshop.ordering.domain.ShippingAddress;
import com.strideshop.pricing.domain.PriceBreakdown;
import com.strideshop.pricing.domain.PriceCalculator;
import com.strideshop.pricing.domain.PricedLine;
import com.strideshop.pricing.domain.PricingContext;
import com.strideshop.pricing.domain.PromoCode;
import com.strideshop.pricing.domain.PromoRules;
import com.strideshop.pricing.domain.ShippingPolicy;
import com.strideshop.shared.domain.Email;
import com.strideshop.shared.domain.Money;
import com.strideshop.shared.domain.SkuId;
import java.time.Duration;
import java.time.Instant;
import java.util.Currency;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Sprint 2 demo (docs/sprints/m0-plan.md §3): two pairs in the cart, one excluded from promotions,
 * a 10% code, member ships free → price breakdown → order → paid → shipped → delivered.
 *
 * <p>This stitches modules together the way the application layer will in M3; it lives in tests
 * because domain packages must not depend on each other.
 */
class M0CheckoutScenarioTest {

  private static final Currency VND = Currency.getInstance("VND");
  private static final Instant NOW = Instant.parse("2026-12-10T10:00:00Z");

  private static Money vnd(long amount) {
    return Money.ofMinor(amount, VND);
  }

  @Test
  void memberBuysTwoPairsWithPromoCode() {
    UUID shoes = UUID.randomUUID();
    SkuId runner = SkuId.newId();
    SkuId collab = SkuId.newId();

    // 1. Pricing
    List<PricedLine> cart =
        List.of(
            new PricedLine(runner, shoes, vnd(2_800_000), 1, false),
            new PricedLine(collab, shoes, vnd(5_000_000), 1, true)); // excluded from promotions
    PromoCode code =
        PromoCode.percentOff(
            "HOLIDAY10",
            10,
            new PromoRules(
                NOW.minus(Duration.ofDays(1)),
                NOW.plus(Duration.ofDays(7)),
                1_000,
                vnd(1_000_000),
                Set.of()));
    PriceCalculator calculator =
        PriceCalculator.standard(new ShippingPolicy(vnd(2_000_000), vnd(30_000)));

    PriceBreakdown price = calculator.calculate(new PricingContext(cart, true, code, NOW, VND));

    assertThat(price.subtotal()).isEqualTo(vnd(7_800_000));
    assertThat(price.discount()).isEqualTo(vnd(280_000)); // 10% of the eligible 2,800,000 only
    assertThat(price.shippingFee()).isEqualTo(vnd(0)); // member
    assertThat(price.total()).isEqualTo(vnd(7_520_000));

    // 2. Place the order with the computed charges, then use the code
    NewOrder spec =
        new NewOrder(
            OrderId.newId(),
            OrderNumber.of(2026, 42),
            UUID.randomUUID(),
            Email.of("member@example.com"),
            new ShippingAddress(
                "Tran Thi B",
                "+84 912 345 678",
                "12 Nguyen Hue",
                null,
                null,
                "Quan 1",
                "Ho Chi Minh"),
            List.of(
                new OrderLine(
                    runner,
                    "Evo Runner 2",
                    "Core Black",
                    "42",
                    "https://cdn/1.webp",
                    vnd(2_800_000),
                    1),
                new OrderLine(
                    collab, "Collab Low", "Cream", "42", "https://cdn/2.webp", vnd(5_000_000), 1)),
            new OrderCharges(
                price.subtotal(), price.discount(), price.shippingFee(), price.total()),
            PaymentMethod.CARD);
    Order order = Order.place(spec, NOW);
    code.redeem(NOW);

    // 3. Lifecycle
    order.markPaid("pi_demo", NOW.plus(Duration.ofMinutes(2)));
    order.startProcessing(NOW.plus(Duration.ofHours(2)));
    order.ship("VN000111222", NOW.plus(Duration.ofDays(1)));
    order.deliver(NOW.plus(Duration.ofDays(3)));

    assertThat(order.status()).isEqualTo(OrderStatus.DELIVERED);
    assertThat(order.charges().total()).isEqualTo(vnd(7_520_000));
    assertThat(order.shippingAddress().phone()).isEqualTo("0912345678");
    assertThat(order.history())
        .extracting(c -> c.to())
        .containsExactly(
            OrderStatus.PENDING_PAYMENT,
            OrderStatus.PAID,
            OrderStatus.PROCESSING,
            OrderStatus.SHIPPED,
            OrderStatus.DELIVERED);
    assertThat(order.pullEvents()).hasSize(3); // placed, paid, delivered
    assertThat(code.usedCount()).isEqualTo(1);
  }
}
