package com.strideshop.ordering.domain.model;

import static com.strideshop.ordering.domain.model.OrderFixtures.CART;
import static com.strideshop.ordering.domain.model.OrderFixtures.CART_VERSION;
import static com.strideshop.ordering.domain.model.OrderFixtures.NOW;
import static com.strideshop.ordering.domain.model.OrderFixtures.STAFF;
import static com.strideshop.ordering.domain.model.OrderFixtures.address;
import static com.strideshop.ordering.domain.model.OrderFixtures.line;
import static com.strideshop.ordering.domain.model.OrderFixtures.newOrder;
import static com.strideshop.ordering.domain.model.OrderFixtures.orderIn;
import static com.strideshop.ordering.domain.model.OrderFixtures.place;
import static com.strideshop.ordering.domain.model.OrderFixtures.placed;
import static com.strideshop.ordering.domain.model.OrderFixtures.usd;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import com.strideshop.common.domain.error.DomainException;
import com.strideshop.ordering.domain.event.OrderCancelledEvent;
import com.strideshop.ordering.domain.event.OrderDeliveredEvent;
import com.strideshop.ordering.domain.event.OrderPaidEvent;
import com.strideshop.ordering.domain.event.OrderPlacedEvent;
import com.strideshop.ordering.domain.event.OrderReturnedEvent;
import com.strideshop.ordering.domain.exception.InvalidOrderTransitionException;
import com.strideshop.ordering.domain.model.OrderFixtures.OrderSpec;

class OrderTest {

    @Nested
    class Placing {
        @Test
        void cardOrder_startsPendingPayment_withSnapshotAndTotals() {
            OrderSpec spec = newOrder(PaymentMethod.CARD);

            Order order = place(spec, NOW);

            assertThat(order.getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
            assertThat(order.getId()).isNotNull();
            assertThat(order.getNumber()).isEqualTo(spec.number());
            assertThat(order.getCustomerId()).isEqualTo(spec.customerId());
            assertThat(order.getEmail()).isEqualTo(spec.email());
            assertThat(order.getShippingAddress()).isEqualTo(spec.shippingAddress());
            assertThat(order.getPaymentMethod()).isEqualTo(PaymentMethod.CARD);
            assertThat(order.getLines()).isEqualTo(spec.lines());
            assertThat(order.getCharges().total()).isEqualTo(usd(23_500));
            assertThat(order.getPlacedAt()).isEqualTo(NOW);
            assertThat(order.getCartId()).isEqualTo(CART);
            assertThat(order.getCartVersion()).isEqualTo(CART_VERSION);
            assertThat(order.getHistory())
                    .containsExactly(
                            new StatusChange(
                                    null,
                                    OrderStatus.PENDING_PAYMENT,
                                    NOW,
                                    "placed",
                                    spec.customerId()));
        }

        @Test
        void codOrder_isConfirmedImmediately() {
            Order order = placed(PaymentMethod.COD);

            assertThat(order.getStatus()).isEqualTo(OrderStatus.CONFIRMED_COD);
            assertThat(order.getHistory())
                    .extracting(StatusChange::to)
                    .containsExactly(OrderStatus.PENDING_PAYMENT, OrderStatus.CONFIRMED_COD);
        }

        @Test
        void guestOrder_hasNoCustomerId() {
            OrderSpec s = newOrder(PaymentMethod.CARD);
            OrderSpec guest =
                    new OrderSpec(
                            s.number(),
                            null,
                            s.email(),
                            s.shippingAddress(),
                            s.lines(),
                            s.charges(),
                            s.paymentMethod());

            assertThat(place(guest, NOW).getCustomerId()).isNull();
        }

        /** ORD-11: the cart and its version name what was bought only together. */
        @ParameterizedTest
        @CsvSource({"true, false", "false, true"})
        void cartAndCartVersion_comeTogether(boolean withCart, boolean withVersion) {
            OrderSpec s = newOrder(PaymentMethod.COD);

            assertThatThrownBy(
                            () ->
                                    Order.place(
                                            s.number(),
                                            s.customerId(),
                                            withCart ? CART : null,
                                            withVersion ? CART_VERSION : null,
                                            s.email(),
                                            s.shippingAddress(),
                                            s.lines(),
                                            s.charges(),
                                            s.paymentMethod(),
                                            NOW))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("cartVersion");
        }

        @Test
        void withoutCart_hasNoCartVersionEither() {
            OrderSpec s = newOrder(PaymentMethod.COD);

            Order order =
                    Order.place(
                            s.number(),
                            s.customerId(),
                            null,
                            null,
                            s.email(),
                            s.shippingAddress(),
                            s.lines(),
                            s.charges(),
                            s.paymentMethod(),
                            NOW);

            assertThat(order.getCartId()).isNull();
            assertThat(order.getCartVersion()).isNull();
        }

        @Test
        void withoutLines_isRejected() {
            OrderSpec s = newOrder(PaymentMethod.CARD);

            assertThatThrownBy(
                            () ->
                                    place(
                                            new OrderSpec(
                                                    s.number(),
                                                    null,
                                                    s.email(),
                                                    s.shippingAddress(),
                                                    List.of(),
                                                    s.charges(),
                                                    s.paymentMethod()),
                                            NOW))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void subtotalNotMatchingLines_isRejected() {
            // lines sum to 250.00 but charges claim subtotal 300.00
            OrderSpec s = newOrder(PaymentMethod.CARD);
            OrderCharges wrong = new OrderCharges(usd(30_000), usd(0), usd(0), usd(30_000));
            OrderSpec spec =
                    new OrderSpec(
                            s.number(),
                            s.customerId(),
                            s.email(),
                            s.shippingAddress(),
                            s.lines(),
                            wrong,
                            s.paymentMethod());

            assertThatThrownBy(() -> place(spec, NOW))
                    .isInstanceOf(DomainException.class)
                    .extracting(e -> ((DomainException) e).getCode())
                    .isEqualTo("ORDER_TOTAL_MISMATCH");
        }

        @Test
        void linesAreReadOnly() {
            Order order = placed(PaymentMethod.CARD);

            assertThatThrownBy(() -> order.getLines().clear())
                    .isInstanceOf(UnsupportedOperationException.class);
            assertThatThrownBy(() -> order.getHistory().clear())
                    .isInstanceOf(UnsupportedOperationException.class);
        }
    }

    /** Every action against every status: allowed ones move to the target, others are rejected. */
    @Nested
    class StateMachine {

        enum Action {
            MARK_PAID(OrderStatus.PAID, Set.of(OrderStatus.PENDING_PAYMENT)),
            EXPIRE(OrderStatus.EXPIRED, Set.of(OrderStatus.PENDING_PAYMENT)),
            CANCEL(
                    OrderStatus.CANCELLED,
                    Set.of(
                            OrderStatus.PENDING_PAYMENT,
                            OrderStatus.CONFIRMED_COD,
                            OrderStatus.PAID,
                            OrderStatus.PROCESSING,
                            OrderStatus.SHIPPED)),
            START_PROCESSING(
                    OrderStatus.PROCESSING, Set.of(OrderStatus.PAID, OrderStatus.CONFIRMED_COD)),
            SHIP(OrderStatus.SHIPPED, Set.of(OrderStatus.PROCESSING)),
            DELIVER(OrderStatus.DELIVERED, Set.of(OrderStatus.SHIPPED)),
            REQUEST_RETURN(OrderStatus.RETURN_REQUESTED, Set.of(OrderStatus.DELIVERED)),
            MARK_RETURNED(OrderStatus.RETURNED, Set.of(OrderStatus.RETURN_REQUESTED));

            final OrderStatus target;
            final Set<OrderStatus> allowedFrom;

            Action(OrderStatus target, Set<OrderStatus> allowedFrom) {
                this.target = target;
                this.allowedFrom = allowedFrom;
            }

            void apply(Order o, Instant at) {
                switch (this) {
                    case MARK_PAID -> o.markPaid("pi_999", at);
                    case EXPIRE -> o.expire(at);
                    case CANCEL -> o.cancel("test", null, at);
                    case START_PROCESSING -> o.startProcessing(STAFF, at);
                    case SHIP -> o.ship("VN000", STAFF, at);
                    case DELIVER -> o.deliver(STAFF, at);
                    case REQUEST_RETURN -> o.requestReturn("test", at);
                    case MARK_RETURNED -> o.markReturned(at);
                }
            }
        }

        static Stream<Arguments> everyStatusAndAction() {
            return Arrays.stream(OrderStatus.values())
                    .flatMap(s -> Arrays.stream(Action.values()).map(a -> Arguments.of(s, a)));
        }

        @ParameterizedTest(name = "{1} from {0}")
        @MethodSource("everyStatusAndAction")
        void transition(OrderStatus from, Action action) {
            Order order = orderIn(from);
            int historySize = order.getHistory().size();
            Instant at = NOW.plus(Duration.ofHours(1));

            if (action.allowedFrom.contains(from)) {
                action.apply(order, at);

                assertThat(order.getStatus()).isEqualTo(action.target);
                assertThat(order.getHistory()).hasSize(historySize + 1);
                StatusChange last = order.getHistory().getLast();
                assertThat(last.from()).isEqualTo(from);
                assertThat(last.to()).isEqualTo(action.target);
                assertThat(last.at()).isEqualTo(at);
            } else {
                assertThatThrownBy(() -> action.apply(order, at))
                        .isInstanceOfSatisfying(
                                InvalidOrderTransitionException.class,
                                e -> {
                                    assertThat(e.getCode()).isEqualTo("ORDER_INVALID_TRANSITION");
                                    assertThat(e.getFrom()).isEqualTo(from);
                                    assertThat(e.getTo()).isEqualTo(action.target);
                                });
                assertThat(order.getStatus()).isEqualTo(from);
                assertThat(order.getHistory()).hasSize(historySize);
            }
        }

        @Test
        void actionTableMatchesOrderStatusRules() {
            for (Action a : Action.values()) {
                for (OrderStatus s : OrderStatus.values()) {
                    assertThat(s.canTransitionTo(a.target))
                            .as("%s -> %s", s, a.target)
                            .isEqualTo(a.allowedFrom.contains(s));
                }
            }
        }
    }

    @Nested
    class Details {
        @Test
        void markPaid_storesPaymentReference() {
            Order order = placed(PaymentMethod.CARD);

            order.markPaid("pi_123", NOW);

            assertThat(order.getPaymentRef()).isEqualTo("pi_123");
        }

        @Test
        void markPaid_requiresReference() {
            Order order = placed(PaymentMethod.CARD);

            assertThatThrownBy(() -> order.markPaid(" ", NOW))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThat(order.getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
        }

        @Test
        void ship_storesTrackingNumber_andRequiresIt() {
            Order order = orderIn(OrderStatus.PROCESSING);

            assertThatThrownBy(() -> order.ship("", STAFF, NOW))
                    .isInstanceOf(IllegalArgumentException.class);
            order.ship("VN123", STAFF, NOW);

            assertThat(order.getTrackingNo()).isEqualTo("VN123");
        }

        @Test
        void cancellingPaidOrder_requiresRefund() {
            Order order = orderIn(OrderStatus.PAID);

            order.cancel("customer request", null, NOW);

            assertThat(order.isRefundRequired()).isTrue();
            assertThat(order.getHistory().getLast().note()).isEqualTo("customer request");
        }

        /** FR-ORD-06: once the warehouse has the order, only staff know where the units are. */
        @ParameterizedTest
        @EnumSource(OrderStatus.class)
        void customerCancels_onlyBeforeTheWarehouseHasTheOrder(OrderStatus from) {
            Order order = orderIn(from);
            Set<OrderStatus> allowed =
                    Set.of(
                            OrderStatus.PENDING_PAYMENT,
                            OrderStatus.PAID,
                            OrderStatus.CONFIRMED_COD);

            if (allowed.contains(from)) {
                order.cancelByCustomer(NOW);

                assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
                assertThat(order.getHistory().getLast())
                        .isEqualTo(
                                new StatusChange(
                                        from,
                                        OrderStatus.CANCELLED,
                                        NOW,
                                        "cancelled by customer",
                                        order.getCustomerId()));
            } else {
                assertThatThrownBy(() -> order.cancelByCustomer(NOW))
                        .isInstanceOfSatisfying(
                                InvalidOrderTransitionException.class,
                                e -> assertThat(e.getFrom()).isEqualTo(from));
                assertThat(order.getStatus()).isEqualTo(from);
            }
        }

        @Test
        void cancellingUnpaidOrder_needsNoRefund() {
            Order card = orderIn(OrderStatus.PENDING_PAYMENT);
            Order cod = orderIn(OrderStatus.CONFIRMED_COD);

            card.cancel("x", null, NOW);
            cod.cancel("x", null, NOW);

            assertThat(card.isRefundRequired()).isFalse();
            assertThat(cod.isRefundRequired()).isFalse();
        }

        /** ORD-10, FR-ORD-09: staff cancels an order being packed, or one that came back. */
        @Test
        void staffCancellingACardOrderInTheWarehouse_orBackFromDelivery_requiresRefund() {
            Order processing = orderIn(OrderStatus.PROCESSING);
            Order shipped = orderIn(OrderStatus.SHIPPED);

            processing.cancel("damaged in stock", STAFF, NOW);
            shipped.cancel("courier could not deliver", STAFF, NOW);

            assertThat(processing.isRefundRequired()).isTrue();
            assertThat(shipped.isRefundRequired()).isTrue();
            assertThat(shipped.getHistory().getLast())
                    .isEqualTo(
                            new StatusChange(
                                    OrderStatus.SHIPPED,
                                    OrderStatus.CANCELLED,
                                    NOW,
                                    "courier could not deliver",
                                    STAFF));
            assertThat(shipped.pullDomainEvents())
                    .last()
                    .isInstanceOfSatisfying(
                            OrderCancelledEvent.class,
                            e -> {
                                assertThat(e.previousStatus()).isEqualTo("SHIPPED");
                                assertThat(e.refundRequired()).isTrue();
                            });
        }

        @Test
        void cancellingAShippedCodOrder_needsNoRefund_nothingWasCollected() {
            Order cod = orderIn(OrderStatus.CONFIRMED_COD);
            cod.startProcessing(STAFF, NOW);
            cod.ship("VN1", STAFF, NOW);

            cod.cancel("courier could not deliver", STAFF, NOW);

            assertThat(cod.isRefundRequired()).isFalse();
        }

        @Test
        void everyChange_recordsWhoMadeIt() {
            OrderFixtures.OrderSpec spec = OrderFixtures.newOrder(PaymentMethod.CARD);
            UUID member = spec.customerId();
            Order order = place(spec, NOW);
            order.markPaid("pi_1", NOW);
            order.startProcessing(STAFF, NOW);
            order.ship("VN1", STAFF, NOW);
            order.deliver(STAFF, NOW);

            assertThat(order.getHistory())
                    .extracting(StatusChange::by)
                    .containsExactly(member, null, STAFF, STAFF, STAFF);
        }

        @Test
        void deliver_recordsDeliveryTime() {
            Order order = orderIn(OrderStatus.SHIPPED);
            Instant at = NOW.plus(Duration.ofDays(3));

            order.deliver(STAFF, at);

            assertThat(order.getDeliveredAt()).isEqualTo(at);
        }

        @Test
        void returnWithin30Days_isAllowed() {
            Order order = orderIn(OrderStatus.SHIPPED);
            order.deliver(STAFF, NOW);

            order.requestReturn("too small", NOW.plus(Duration.ofDays(29)));

            assertThat(order.getStatus()).isEqualTo(OrderStatus.RETURN_REQUESTED);
        }

        @Test
        void returnAfter30Days_isRejected() {
            Order order = orderIn(OrderStatus.SHIPPED);
            order.deliver(STAFF, NOW);

            assertThatThrownBy(() -> order.requestReturn("late", NOW.plus(Duration.ofDays(30))))
                    .isInstanceOf(DomainException.class)
                    .extracting(e -> ((DomainException) e).getCode())
                    .isEqualTo("RETURN_WINDOW_EXPIRED");
            assertThat(order.getStatus()).isEqualTo(OrderStatus.DELIVERED);
        }
    }

    @Nested
    class Events {
        @Test
        void place_raisesOrderPlaced() {
            Order order = placed(PaymentMethod.CARD);

            assertThat(order.pullDomainEvents())
                    .usingRecursiveFieldByFieldElementComparatorIgnoringFields("eventId")
                    .containsExactly(
                            OrderPlacedEvent.of(
                                    order.getId(),
                                    order.getNumber().value(),
                                    OrderFixtures.CART,
                                    quantitiesOf(order),
                                    PaymentMethod.CARD,
                                    NOW));
        }

        @Test
        void pullEvents_returnsEachEventOnce() {
            Order order = placed(PaymentMethod.CARD);

            order.pullDomainEvents();

            assertThat(order.pullDomainEvents()).isEmpty();
        }

        @Test
        void lifecycle_raisesPaidCancelledDelivered() {
            Order paid = placed(PaymentMethod.CARD);
            paid.pullDomainEvents();
            paid.markPaid("pi_1", NOW);
            paid.cancel("x", null, NOW);

            assertThat(paid.pullDomainEvents())
                    .usingRecursiveFieldByFieldElementComparatorIgnoringFields("eventId")
                    .containsExactly(
                            OrderPaidEvent.of(
                                    paid.getId(),
                                    OrderFixtures.CART,
                                    quantitiesOf(paid),
                                    "pi_1",
                                    NOW),
                            OrderCancelledEvent.of(
                                    paid.getId(), OrderStatus.PAID, quantitiesOf(paid), true, NOW));

            Order shipped = orderIn(OrderStatus.SHIPPED);
            shipped.pullDomainEvents();
            shipped.deliver(STAFF, NOW);

            assertThat(shipped.pullDomainEvents())
                    .usingRecursiveFieldByFieldElementComparatorIgnoringFields("eventId")
                    .containsExactly(OrderDeliveredEvent.of(shipped.getId(), NOW));
        }
    }

    @Nested
    class Values {
        @Test
        void orderLine_totalAndValidation() {
            assertThat(line(10_000, 3).lineTotal()).isEqualTo(usd(30_000));
            // the cart refuses these first, so here they can only be a programming error
            assertThatThrownBy(() -> line(10_000, 0)).isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> line(10_000, 6)).isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void orderLine_requiresSnapshotText() {
            OrderLine ok = line(100, 1);

            assertThatThrownBy(
                            () -> new OrderLine(ok.skuId(), " ", "c", "42", "u", ok.unitPrice(), 1))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void charges_totalMustAddUp() {
            assertThat(new OrderCharges(usd(100), usd(10), usd(5), usd(95)).total())
                    .isEqualTo(usd(95));

            assertThatThrownBy(() -> new OrderCharges(usd(100), usd(10), usd(5), usd(100)))
                    .isInstanceOf(DomainException.class)
                    .extracting(e -> ((DomainException) e).getCode())
                    .isEqualTo("ORDER_TOTAL_MISMATCH");
        }

        @Test
        void charges_discountCannotExceedSubtotal() {
            assertThatThrownBy(() -> new OrderCharges(usd(100), usd(101), usd(0), usd(0)))
                    .isInstanceOf(DomainException.class);
        }

        @Test
        void place_requiresEmail() {
            OrderSpec s = newOrder(PaymentMethod.CARD);

            assertThatThrownBy(
                            () ->
                                    place(
                                            new OrderSpec(
                                                    s.number(),
                                                    null,
                                                    null,
                                                    address(),
                                                    s.lines(),
                                                    s.charges(),
                                                    PaymentMethod.CARD),
                                            NOW))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void nothingLeavesATerminalStatus() {
            for (OrderStatus end :
                    List.of(OrderStatus.CANCELLED, OrderStatus.EXPIRED, OrderStatus.RETURNED)) {
                assertThat(OrderStatus.values()).noneMatch(end::canTransitionTo);
            }
        }
    }

    /** Các biên tìm ra nhờ mutation testing (QA-01). */
    @Nested
    class Boundaries {
        @Test
        void orderLine_acceptsFive_andStripsText() {
            OrderLine l =
                    new OrderLine(
                            UUID.randomUUID(),
                            "  Evo Runner ",
                            "Black",
                            "42",
                            "https://cdn/1.webp",
                            usd(100),
                            5);

            assertThat(l.quantity()).isEqualTo(5);
            assertThat(l.productName()).isEqualTo("Evo Runner");
        }

        @Test
        void statusChange_noteIsStripped_nullBecomesEmpty() {
            assertThat(new StatusChange(null, OrderStatus.PAID, NOW, null).note()).isEmpty();
            assertThat(new StatusChange(null, OrderStatus.PAID, NOW, " x ").note()).isEqualTo("x");
            assertThat(new StatusChange(null, OrderStatus.PAID, NOW, "x").by()).isNull();
        }
    }

    /** Events other modules need to move stock and money correctly (review after M0). */
    @Nested
    class StockAndRefundEvents {
        @Test
        void codOrder_announcesPaymentMethod_soInventoryCommitsAtOnce() {
            Order order = placed(PaymentMethod.COD);

            assertThat(order.pullDomainEvents())
                    .usingRecursiveFieldByFieldElementComparatorIgnoringFields("eventId")
                    .containsExactly(
                            OrderPlacedEvent.of(
                                    order.getId(),
                                    order.getNumber().value(),
                                    OrderFixtures.CART,
                                    quantitiesOf(order),
                                    PaymentMethod.COD,
                                    NOW));
        }

        @Test
        void cancelledEvent_carriesPreviousStatus() {
            Order cod = orderIn(OrderStatus.CONFIRMED_COD);
            cod.pullDomainEvents();

            cod.cancel("changed mind", null, NOW);

            assertThat(cod.pullDomainEvents())
                    .usingRecursiveFieldByFieldElementComparatorIgnoringFields("eventId")
                    .containsExactly(
                            OrderCancelledEvent.of(
                                    cod.getId(),
                                    OrderStatus.CONFIRMED_COD,
                                    quantitiesOf(cod),
                                    false,
                                    NOW));
        }

        @Test
        void returnedOrder_requiresRefund_andRaisesEvent() {
            Order order = orderIn(OrderStatus.RETURN_REQUESTED);
            order.pullDomainEvents();

            order.markReturned(NOW);

            assertThat(order.isRefundRequired()).isTrue();
            assertThat(order.getHistory().getLast().note()).isEqualTo("returned");
            assertThat(order.pullDomainEvents())
                    .usingRecursiveFieldByFieldElementComparatorIgnoringFields("eventId")
                    .containsExactly(OrderReturnedEvent.of(order.getId(), NOW));
        }
    }

    @Test
    void builder_rebuildsStoredOrder() {
        Order placed = placed(PaymentMethod.CARD);

        Order stored =
                Order.builder()
                        .id(placed.getId())
                        .number(placed.getNumber())
                        .customerId(placed.getCustomerId())
                        .email(placed.getEmail())
                        .shippingAddress(placed.getShippingAddress())
                        .lines(placed.getLines())
                        .charges(placed.getCharges())
                        .paymentMethod(PaymentMethod.CARD)
                        .placedAt(NOW)
                        .status(OrderStatus.PAID)
                        .paymentRef("pi_1")
                        .history(placed.getHistory())
                        .build();

        assertThat(stored).isEqualTo(placed);
        assertThat(stored.getHistory()).hasSize(1);
        stored.startProcessing(STAFF, NOW);
        assertThat(stored.getStatus()).isEqualTo(OrderStatus.PROCESSING);
        assertThat(Order.builder().build().getLines()).isEmpty();
        assertThat(Order.builder().build().getHistory()).isEmpty();
    }

    /** 2 of the first line, 1 of the second ({@link OrderFixtures#newOrder}). */
    private static Map<UUID, Integer> quantitiesOf(Order order) {
        return Map.of(
                order.getLines().get(0).skuId(), 2,
                order.getLines().get(1).skuId(), 1);
    }

    @Test
    void isPlacedBy_onlyTheAccountThatPlacedIt_guestOrdersBelongToNobody() {
        UUID lan = UUID.randomUUID();

        assertThat(Order.builder().customerId(lan).build().isPlacedBy(lan)).isTrue();
        assertThat(Order.builder().customerId(lan).build().isPlacedBy(UUID.randomUUID())).isFalse();
        assertThat(Order.builder().customerId(lan).build().isPlacedBy(null)).isFalse();
        assertThat(Order.builder().build().isPlacedBy(null)).isFalse();
    }
}
