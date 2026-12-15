package com.strideshop;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.Currency;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.strideshop.common.domain.model.Email;
import com.strideshop.common.domain.model.Money;
import com.strideshop.ordering.domain.model.Order;
import com.strideshop.ordering.domain.model.OrderCharges;
import com.strideshop.ordering.domain.model.OrderLine;
import com.strideshop.ordering.domain.model.OrderNumber;
import com.strideshop.ordering.domain.model.OrderStatus;
import com.strideshop.ordering.domain.model.PaymentMethod;
import com.strideshop.ordering.domain.model.ShippingAddress;
import com.strideshop.ordering.domain.model.StatusChange;
import com.strideshop.pricing.domain.model.PriceBreakdown;
import com.strideshop.pricing.domain.model.PricedLine;
import com.strideshop.pricing.domain.model.PricingContext;
import com.strideshop.pricing.domain.model.PromoCode;
import com.strideshop.pricing.domain.model.PromoRules;
import com.strideshop.pricing.domain.model.ShippingPolicy;
import com.strideshop.pricing.domain.service.PriceCalculator;

/**
 * Demo sprint 2 (docs/sprints/m0-plan.md §3): hai đôi trong giỏ, một đôi không được khuyến mãi, mã
 * giảm 10%, thành viên được miễn phí ship → bảng giá → đặt đơn → trả tiền → giao → đã nhận.
 *
 * <p>Test này nối các module như tầng application sẽ làm ở M3; nó nằm ở test vì domain các module
 * không được phụ thuộc lẫn nhau.
 */
class M0CheckoutScenarioTest {

    private static final Currency VND = Currency.getInstance("VND");
    private static final Instant NOW = Instant.parse("2026-12-10T10:00:00Z");
    private static final UUID STAFF = UUID.randomUUID();

    private static Money vnd(long amount) {
        return Money.ofMinor(amount, VND);
    }

    @Test
    void memberBuysTwoPairsWithPromoCode() {
        UUID shoes = UUID.randomUUID();
        UUID runner = UUID.randomUUID();
        UUID collab = UUID.randomUUID();

        // 1. Tính giá
        List<PricedLine> cart =
                List.of(
                        new PricedLine(runner, shoes, vnd(2_800_000), 1, false),
                        new PricedLine(collab, shoes, vnd(5_000_000), 1, true)); // không KM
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

        assertThat(price.getSubtotal()).isEqualTo(vnd(7_800_000));
        assertThat(price.getDiscount()).isEqualTo(vnd(280_000)); // 10% của 2.800.000 được KM
        assertThat(price.getShippingFee()).isEqualTo(vnd(0)); // thành viên
        assertThat(price.getTotal()).isEqualTo(vnd(7_520_000));

        // 2. Đặt đơn với số tiền vừa tính, rồi trừ lượt dùng mã
        Order order =
                Order.place(
                        OrderNumber.of(2026, 42),
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        0L,
                        new Email("member@example.com"),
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
                                        "Midnight Black",
                                        "42",
                                        "https://cdn/1.webp",
                                        vnd(2_800_000),
                                        1),
                                new OrderLine(
                                        collab,
                                        "Collab Low",
                                        "Cream",
                                        "42",
                                        "https://cdn/2.webp",
                                        vnd(5_000_000),
                                        1)),
                        new OrderCharges(
                                price.getSubtotal(),
                                price.getDiscount(),
                                price.getShippingFee(),
                                price.getTotal()),
                        PaymentMethod.CARD,
                        NOW);
        code.redeem(NOW);

        // 3. Vòng đời đơn
        order.markPaid("pi_demo", NOW.plus(Duration.ofMinutes(2)));
        order.startProcessing(STAFF, NOW.plus(Duration.ofHours(2)));
        order.ship("VN000111222", STAFF, NOW.plus(Duration.ofDays(1)));
        order.deliver(STAFF, NOW.plus(Duration.ofDays(3)));

        assertThat(order.getStatus()).isEqualTo(OrderStatus.DELIVERED);
        assertThat(order.getCharges().total()).isEqualTo(vnd(7_520_000));
        assertThat(order.getShippingAddress().phone()).isEqualTo("0912345678");
        assertThat(order.getHistory())
                .extracting(StatusChange::to)
                .containsExactly(
                        OrderStatus.PENDING_PAYMENT,
                        OrderStatus.PAID,
                        OrderStatus.PROCESSING,
                        OrderStatus.SHIPPED,
                        OrderStatus.DELIVERED);
        assertThat(order.pullDomainEvents()).hasSize(3); // placed, paid, delivered
        assertThat(code.getUsedCount()).isEqualTo(1);
    }
}
