package com.strideshop.ordering.domain;

import static com.strideshop.ordering.domain.OrderFixtures.NOW;
import static com.strideshop.ordering.domain.OrderFixtures.address;
import static com.strideshop.ordering.domain.OrderFixtures.line;
import static com.strideshop.ordering.domain.OrderFixtures.newOrder;
import static com.strideshop.ordering.domain.OrderFixtures.orderIn;
import static com.strideshop.ordering.domain.OrderFixtures.placed;
import static com.strideshop.ordering.domain.OrderFixtures.usd;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.strideshop.shared.domain.DomainException;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class OrderTest {

  @Nested
  class Placing {
    @Test
    void cardOrder_startsPendingPayment_withSnapshotAndTotals() {
      NewOrder spec = newOrder(PaymentMethod.CARD);

      Order order = Order.place(spec, NOW);

      assertThat(order.status()).isEqualTo(OrderStatus.PENDING_PAYMENT);
      assertThat(order.id()).isEqualTo(spec.id());
      assertThat(order.number()).isEqualTo(spec.number());
      assertThat(order.customerId()).contains(spec.customerId());
      assertThat(order.email()).isEqualTo(spec.email());
      assertThat(order.shippingAddress()).isEqualTo(spec.shippingAddress());
      assertThat(order.paymentMethod()).isEqualTo(PaymentMethod.CARD);
      assertThat(order.lines()).isEqualTo(spec.lines());
      assertThat(order.charges().total()).isEqualTo(usd(23_500));
      assertThat(order.placedAt()).isEqualTo(NOW);
      assertThat(order.history())
          .containsExactly(new StatusChange(null, OrderStatus.PENDING_PAYMENT, NOW, "placed"));
    }

    @Test
    void codOrder_isConfirmedImmediately() {
      Order order = placed(PaymentMethod.COD);

      assertThat(order.status()).isEqualTo(OrderStatus.CONFIRMED_COD);
      assertThat(order.history())
          .extracting(StatusChange::to)
          .containsExactly(OrderStatus.PENDING_PAYMENT, OrderStatus.CONFIRMED_COD);
    }

    @Test
    void guestOrder_hasNoCustomerId() {
      NewOrder s = newOrder(PaymentMethod.CARD);
      NewOrder guest =
          new NewOrder(
              s.id(),
              s.number(),
              null,
              s.email(),
              s.shippingAddress(),
              s.lines(),
              s.charges(),
              s.paymentMethod());

      assertThat(Order.place(guest, NOW).customerId()).isEmpty();
    }

    @Test
    void withoutLines_isRejected() {
      NewOrder s = newOrder(PaymentMethod.CARD);

      assertThatThrownBy(
              () ->
                  new NewOrder(
                      s.id(),
                      s.number(),
                      null,
                      s.email(),
                      s.shippingAddress(),
                      List.of(),
                      s.charges(),
                      s.paymentMethod()))
          .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void subtotalNotMatchingLines_isRejected() {
      // lines sum to 250.00 but charges claim subtotal 300.00
      NewOrder s = newOrder(PaymentMethod.CARD);
      OrderCharges wrong = new OrderCharges(usd(30_000), usd(0), usd(0), usd(30_000));
      NewOrder spec =
          new NewOrder(
              s.id(),
              s.number(),
              s.customerId(),
              s.email(),
              s.shippingAddress(),
              s.lines(),
              wrong,
              s.paymentMethod());

      assertThatThrownBy(() -> Order.place(spec, NOW))
          .isInstanceOf(DomainException.class)
          .extracting(e -> ((DomainException) e).code())
          .isEqualTo("ORDER_TOTAL_MISMATCH");
    }

    @Test
    void linesAreReadOnly() {
      Order order = placed(PaymentMethod.CARD);

      assertThatThrownBy(() -> order.lines().clear())
          .isInstanceOf(UnsupportedOperationException.class);
      assertThatThrownBy(() -> order.history().clear())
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
          Set.of(OrderStatus.PENDING_PAYMENT, OrderStatus.CONFIRMED_COD, OrderStatus.PAID)),
      START_PROCESSING(OrderStatus.PROCESSING, Set.of(OrderStatus.PAID, OrderStatus.CONFIRMED_COD)),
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
          case CANCEL -> o.cancel("test", at);
          case START_PROCESSING -> o.startProcessing(at);
          case SHIP -> o.ship("VN000", at);
          case DELIVER -> o.deliver(at);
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
      int historySize = order.history().size();
      Instant at = NOW.plus(Duration.ofHours(1));

      if (action.allowedFrom.contains(from)) {
        action.apply(order, at);

        assertThat(order.status()).isEqualTo(action.target);
        assertThat(order.history()).hasSize(historySize + 1);
        StatusChange last = order.history().getLast();
        assertThat(last.from()).isEqualTo(from);
        assertThat(last.to()).isEqualTo(action.target);
        assertThat(last.at()).isEqualTo(at);
      } else {
        assertThatThrownBy(() -> action.apply(order, at))
            .isInstanceOfSatisfying(
                InvalidOrderTransitionException.class,
                e -> {
                  assertThat(e.code()).isEqualTo("ORDER_INVALID_TRANSITION");
                  assertThat(e.from()).isEqualTo(from);
                  assertThat(e.to()).isEqualTo(action.target);
                });
        assertThat(order.status()).isEqualTo(from);
        assertThat(order.history()).hasSize(historySize);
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

      assertThat(order.paymentRef()).contains("pi_123");
    }

    @Test
    void markPaid_requiresReference() {
      Order order = placed(PaymentMethod.CARD);

      assertThatThrownBy(() -> order.markPaid(" ", NOW))
          .isInstanceOf(IllegalArgumentException.class);
      assertThat(order.status()).isEqualTo(OrderStatus.PENDING_PAYMENT);
    }

    @Test
    void ship_storesTrackingNumber_andRequiresIt() {
      Order order = orderIn(OrderStatus.PROCESSING);

      assertThatThrownBy(() -> order.ship("", NOW)).isInstanceOf(IllegalArgumentException.class);
      order.ship("VN123", NOW);

      assertThat(order.trackingNo()).contains("VN123");
    }

    @Test
    void cancellingPaidOrder_requiresRefund() {
      Order order = orderIn(OrderStatus.PAID);

      order.cancel("customer request", NOW);

      assertThat(order.isRefundRequired()).isTrue();
      assertThat(order.history().getLast().note()).isEqualTo("customer request");
    }

    @Test
    void cancellingUnpaidOrder_needsNoRefund() {
      Order card = orderIn(OrderStatus.PENDING_PAYMENT);
      Order cod = orderIn(OrderStatus.CONFIRMED_COD);

      card.cancel("x", NOW);
      cod.cancel("x", NOW);

      assertThat(card.isRefundRequired()).isFalse();
      assertThat(cod.isRefundRequired()).isFalse();
    }

    @Test
    void deliver_recordsDeliveryTime() {
      Order order = orderIn(OrderStatus.SHIPPED);
      Instant at = NOW.plus(Duration.ofDays(3));

      order.deliver(at);

      assertThat(order.deliveredAt()).contains(at);
    }

    @Test
    void returnWithin30Days_isAllowed() {
      Order order = orderIn(OrderStatus.SHIPPED);
      order.deliver(NOW);

      order.requestReturn("too small", NOW.plus(Duration.ofDays(29)));

      assertThat(order.status()).isEqualTo(OrderStatus.RETURN_REQUESTED);
    }

    @Test
    void returnAfter30Days_isRejected() {
      Order order = orderIn(OrderStatus.SHIPPED);
      order.deliver(NOW);

      assertThatThrownBy(() -> order.requestReturn("late", NOW.plus(Duration.ofDays(30))))
          .isInstanceOf(DomainException.class)
          .extracting(e -> ((DomainException) e).code())
          .isEqualTo("RETURN_WINDOW_EXPIRED");
      assertThat(order.status()).isEqualTo(OrderStatus.DELIVERED);
    }
  }

  @Nested
  class Events {
    @Test
    void place_raisesOrderPlaced() {
      Order order = placed(PaymentMethod.CARD);

      assertThat(order.pullEvents())
          .containsExactly(
              new OrderEvent.OrderPlaced(order.id(), order.number(), PaymentMethod.CARD, NOW));
    }

    @Test
    void pullEvents_returnsEachEventOnce() {
      Order order = placed(PaymentMethod.CARD);

      order.pullEvents();

      assertThat(order.pullEvents()).isEmpty();
    }

    @Test
    void lifecycle_raisesPaidCancelledDelivered() {
      Order paid = placed(PaymentMethod.CARD);
      paid.pullEvents();
      paid.markPaid("pi_1", NOW);
      paid.cancel("x", NOW);

      assertThat(paid.pullEvents())
          .containsExactly(
              new OrderEvent.OrderPaid(paid.id(), "pi_1", NOW),
              new OrderEvent.OrderCancelled(paid.id(), OrderStatus.PAID, true, NOW));

      Order shipped = orderIn(OrderStatus.SHIPPED);
      shipped.pullEvents();
      shipped.deliver(NOW);

      assertThat(shipped.pullEvents())
          .containsExactly(new OrderEvent.OrderDelivered(shipped.id(), NOW));
    }
  }

  @Nested
  class Values {
    @Test
    void orderLine_totalAndValidation() {
      assertThat(line(10_000, 3).lineTotal()).isEqualTo(usd(30_000));
      assertThatThrownBy(() -> line(10_000, 0)).isInstanceOf(DomainException.class);
      assertThatThrownBy(() -> line(10_000, 6))
          .isInstanceOf(DomainException.class)
          .extracting(e -> ((DomainException) e).code())
          .isEqualTo("CART_LINE_LIMIT_EXCEEDED");
    }

    @Test
    void orderLine_requiresSnapshotText() {
      OrderLine ok = line(100, 1);

      assertThatThrownBy(() -> new OrderLine(ok.skuId(), " ", "c", "42", "u", ok.unitPrice(), 1))
          .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void charges_totalMustAddUp() {
      assertThat(new OrderCharges(usd(100), usd(10), usd(5), usd(95)).total()).isEqualTo(usd(95));

      assertThatThrownBy(() -> new OrderCharges(usd(100), usd(10), usd(5), usd(100)))
          .isInstanceOf(DomainException.class)
          .extracting(e -> ((DomainException) e).code())
          .isEqualTo("ORDER_TOTAL_MISMATCH");
    }

    @Test
    void charges_discountCannotExceedSubtotal() {
      assertThatThrownBy(() -> new OrderCharges(usd(100), usd(101), usd(0), usd(0)))
          .isInstanceOf(DomainException.class);
    }

    @Test
    void newOrder_requiresEmailAndAddress() {
      NewOrder s = newOrder(PaymentMethod.CARD);

      assertThatThrownBy(
              () ->
                  new NewOrder(
                      s.id(),
                      s.number(),
                      null,
                      null,
                      address(),
                      s.lines(),
                      s.charges(),
                      PaymentMethod.CARD))
          .isInstanceOf(NullPointerException.class);
    }

    @Test
    void terminalStatuses() {
      assertThat(OrderStatus.CANCELLED.isTerminal()).isTrue();
      assertThat(OrderStatus.EXPIRED.isTerminal()).isTrue();
      assertThat(OrderStatus.RETURNED.isTerminal()).isTrue();
      assertThat(OrderStatus.DELIVERED.isTerminal()).isFalse();
    }
  }

  /** Edge cases found by mutation testing (QA-01). */
  @Nested
  class Boundaries {
    @Test
    void orderLine_acceptsFive_andStripsText() {
      OrderLine l =
          new OrderLine(
              com.strideshop.shared.domain.SkuId.newId(),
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
    }
  }

  /** Events other modules need to move stock and money correctly (review after M0). */
  @Nested
  class StockAndRefundEvents {
    @Test
    void codOrder_announcesPaymentMethod_soInventoryCommitsAtOnce() {
      Order order = placed(PaymentMethod.COD);

      assertThat(order.pullEvents())
          .containsExactly(
              new OrderEvent.OrderPlaced(order.id(), order.number(), PaymentMethod.COD, NOW));
    }

    @Test
    void cancelledEvent_carriesPreviousStatus() {
      Order cod = orderIn(OrderStatus.CONFIRMED_COD);
      cod.pullEvents();

      cod.cancel("changed mind", NOW);

      assertThat(cod.pullEvents())
          .containsExactly(
              new OrderEvent.OrderCancelled(cod.id(), OrderStatus.CONFIRMED_COD, false, NOW));
    }

    @Test
    void returnedOrder_requiresRefund_andRaisesEvent() {
      Order order = orderIn(OrderStatus.RETURN_REQUESTED);
      order.pullEvents();

      order.markReturned(NOW);

      assertThat(order.isRefundRequired()).isTrue();
      assertThat(order.history().getLast().note()).isEqualTo("returned");
      assertThat(order.pullEvents()).containsExactly(new OrderEvent.OrderReturned(order.id(), NOW));
    }
  }
}
