package com.strideshop.ordering.domain.model;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import com.strideshop.common.domain.model.AggregateRoot;
import com.strideshop.common.domain.model.Email;
import com.strideshop.common.domain.model.Money;
import com.strideshop.common.domain.util.Preconditions;
import com.strideshop.ordering.domain.event.OrderCancelledEvent;
import com.strideshop.ordering.domain.event.OrderDeliveredEvent;
import com.strideshop.ordering.domain.event.OrderPaidEvent;
import com.strideshop.ordering.domain.event.OrderPlacedEvent;
import com.strideshop.ordering.domain.event.OrderReturnedEvent;
import com.strideshop.ordering.domain.exception.InvalidOrderTransitionException;
import com.strideshop.ordering.domain.exception.OrderTotalMismatchException;
import com.strideshop.ordering.domain.exception.ReturnWindowExpiredException;

import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Aggregate root của ordering. Mọi lần đổi trạng thái đi qua một method nghiệp vụ, được kiểm theo
 * bảng chuyển trạng thái của {@link OrderStatus}, ghi vào lịch sử và, nếu module khác cần biết,
 * phát domain event.
 *
 * <p>Bất biến: ít nhất một dòng; {@code charges.subtotal == Σ tiền các dòng}; {@code charges} cộng
 * đúng (xem {@link OrderCharges}); chỉ yêu cầu trả hàng trong {@link #RETURN_WINDOW} sau khi giao.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Order extends AggregateRoot<UUID> {

    /** Khách tự huỷ được khi đơn chưa vào kho xử lý (FR-ORD-06). */
    private static final Set<OrderStatus> CUSTOMER_CANCELLABLE =
            EnumSet.of(OrderStatus.PENDING_PAYMENT, OrderStatus.PAID, OrderStatus.CONFIRMED_COD);

    /** Thời hạn yêu cầu trả hàng tính từ lúc giao. */
    public static final Duration RETURN_WINDOW = Duration.ofDays(30);

    /** Guest xem được trang xác nhận đơn trong bao lâu sau khi đặt (M3 plan D-10). */
    public static final Duration GUEST_ACCESS_WINDOW = Duration.ofHours(1);

    private UUID id;
    private OrderNumber number;

    /** {@code null} với khách vãng lai (BD-02). */
    private UUID customerId;

    /**
     * Giỏ đã đặt ra đơn: xóa khi đơn chắc chắn (D-6), tìm đơn chờ cũ của cùng giỏ (BD-09). {@code
     * null} với đơn đặt trước ORD-06.
     */
    private UUID cartId;

    /**
     * Phiên bản giỏ lúc đặt (ORD-11, M4 plan D-10): cùng {@link #cartId} chỉ đúng những gì đã mua.
     * Hai đơn còn hiệu lực không được trùng cặp này ({@code uk_orders_cart_version}), nên hai tab
     * cùng đặt một giỏ chỉ ra một đơn. {@code null} với đơn đặt trước ORD-11.
     */
    private Long cartVersion;

    private Email email;
    private ShippingAddress shippingAddress;
    private List<OrderLine> lines;
    private OrderCharges charges;
    private PaymentMethod paymentMethod;
    private Instant placedAt;
    private OrderStatus status;
    private String paymentRef;
    private String trackingNo;
    private Instant deliveredAt;
    private boolean refundRequired;

    /**
     * Băm của token trong cookie {@code order_access} (M3 plan D-10); chỉ lưu băm nên lộ DB cũng
     * không đọc được đơn. {@code null} khi chưa cấp.
     */
    private String accessTokenHash;

    private List<StatusChange> history = new ArrayList<>();

    @Builder
    private static Order rehydrate(
            UUID id,
            OrderNumber number,
            UUID customerId,
            UUID cartId,
            Long cartVersion,
            Email email,
            ShippingAddress shippingAddress,
            List<OrderLine> lines,
            OrderCharges charges,
            PaymentMethod paymentMethod,
            Instant placedAt,
            OrderStatus status,
            String paymentRef,
            String trackingNo,
            Instant deliveredAt,
            boolean refundRequired,
            String accessTokenHash,
            List<StatusChange> history) {
        Order order = new Order();
        order.id = id;
        order.number = number;
        order.customerId = customerId;
        order.cartId = cartId;
        order.cartVersion = cartVersion;
        order.email = email;
        order.shippingAddress = shippingAddress;
        order.lines = lines == null ? List.of() : List.copyOf(lines);
        order.charges = charges;
        order.paymentMethod = paymentMethod;
        order.placedAt = placedAt;
        order.status = status;
        order.paymentRef = paymentRef;
        order.trackingNo = trackingNo;
        order.deliveredAt = deliveredAt;
        order.refundRequired = refundRequired;
        order.accessTokenHash = accessTokenHash;
        order.history = history == null ? new ArrayList<>() : new ArrayList<>(history);
        return order;
    }

    /**
     * Đặt đơn mới: đơn thẻ chờ thanh toán, đơn COD được xác nhận ngay.
     *
     * @param cartId giỏ đã đặt ra đơn; {@code null} thì {@code cartVersion} cũng {@code null}
     * @param cartVersion phiên bản giỏ đã đọc ra các dòng hàng (ORD-11), bắt buộc khi có giỏ
     */
    public static Order place(
            OrderNumber number,
            UUID customerId,
            UUID cartId,
            Long cartVersion,
            Email email,
            ShippingAddress shippingAddress,
            List<OrderLine> lines,
            OrderCharges charges,
            PaymentMethod paymentMethod,
            Instant now) {
        Preconditions.requireNonNull(number, "number");
        if ((cartId == null) != (cartVersion == null)) {
            throw new IllegalArgumentException(
                    "cartId and cartVersion go together: " + cartId + ", " + cartVersion);
        }
        Preconditions.requireNonNull(email, "email");
        Preconditions.requireNonNull(shippingAddress, "shippingAddress");
        Preconditions.requireNonNull(charges, "charges");
        Preconditions.requireNonNull(paymentMethod, "paymentMethod");
        Preconditions.requireNonNull(now, "now");
        if (lines == null || lines.isEmpty()) {
            throw new IllegalArgumentException("An order needs at least one line");
        }
        Money linesTotal =
                lines.stream()
                        .map(OrderLine::lineTotal)
                        .reduce(Money.zero(charges.subtotal().currency()), Money::plus);
        if (!linesTotal.equals(charges.subtotal())) {
            throw new OrderTotalMismatchException(
                    "Subtotal " + charges.subtotal() + " does not match lines total " + linesTotal);
        }
        Order order =
                Order.builder()
                        .id(UUID.randomUUID())
                        .number(number)
                        .customerId(customerId)
                        .cartId(cartId)
                        .cartVersion(cartVersion)
                        .email(email)
                        .shippingAddress(shippingAddress)
                        .lines(lines)
                        .charges(charges)
                        .paymentMethod(paymentMethod)
                        .placedAt(now)
                        .status(OrderStatus.PENDING_PAYMENT)
                        .build();
        order.history.add(
                new StatusChange(null, OrderStatus.PENDING_PAYMENT, now, "placed", customerId));
        order.registerEvent(
                OrderPlacedEvent.of(
                        order.id, number.value(), cartId, order.quantities(), paymentMethod, now));
        if (paymentMethod == PaymentMethod.COD) {
            order.transitionTo(OrderStatus.CONFIRMED_COD, now, "cash on delivery", customerId);
        }
        return order;
    }

    /** Cổng thanh toán xác nhận đã trả tiền (FR-CHK-07). */
    public void markPaid(String paymentRef, Instant now) {
        String ref = Preconditions.requireNotBlank(paymentRef, "paymentRef").strip();
        transitionTo(OrderStatus.PAID, now, "payment " + ref, null);
        this.paymentRef = ref;
        registerEvent(OrderPaidEvent.of(id, cartId, quantities(), ref, now));
    }

    private Map<UUID, Integer> quantities() {
        return lines.stream()
                .collect(
                        Collectors.toUnmodifiableMap(
                                OrderLine::skuId, OrderLine::quantity, Integer::sum));
    }

    /** Giữ hàng hết hạn trước khi trả tiền (FR-CHK-04). */
    public void expire(Instant now) {
        transitionTo(OrderStatus.EXPIRED, now, "reservation expired", null);
    }

    /**
     * Khách tự huỷ đơn của mình (FR-ORD-06): chỉ trước khi đơn vào kho xử lý. Đơn đang đóng gói hay
     * đang giao thì chỉ staff huỷ được ({@link #cancel}), vì phải biết hàng đang ở đâu.
     */
    public void cancelByCustomer(Instant now) {
        if (!CUSTOMER_CANCELLABLE.contains(status)) {
            throw new InvalidOrderTransitionException(status, OrderStatus.CANCELLED);
        }
        cancel("cancelled by customer", customerId, now);
    }

    /**
     * Huỷ đơn: khách huỷ trước khi đơn được xử lý ({@link #cancelByCustomer}), hoặc staff huỷ đơn
     * đang xử lý hay giao thất bại (FR-ORD-09). Đơn đã thu tiền qua cổng ({@code paymentRef}) thì
     * phải hoàn tiền; đơn COD chưa thu đồng nào, kể cả khi đã gửi đi.
     *
     * @param by tài khoản huỷ; {@code null} khi là guest hoặc hệ thống
     */
    public void cancel(String reason, UUID by, Instant now) {
        OrderStatus previous = status;
        transitionTo(OrderStatus.CANCELLED, now, reason, by);
        this.refundRequired = paymentRef != null;
        registerEvent(OrderCancelledEvent.of(id, previous, quantities(), refundRequired, now));
    }

    /** Staff bắt đầu nhặt hàng, đóng gói (ORD-10). */
    public void startProcessing(UUID staffId, Instant now) {
        transitionTo(OrderStatus.PROCESSING, now, "picking", staffId);
    }

    /** Đã giao cho đơn vị vận chuyển; phải có mã vận đơn. */
    public void ship(String trackingNo, UUID staffId, Instant now) {
        String tracking = Preconditions.requireNotBlank(trackingNo, "trackingNo").strip();
        transitionTo(OrderStatus.SHIPPED, now, "tracking " + tracking, staffId);
        this.trackingNo = tracking;
    }

    public void deliver(UUID staffId, Instant now) {
        transitionTo(OrderStatus.DELIVERED, now, "delivered", staffId);
        this.deliveredAt = now;
        registerEvent(OrderDeliveredEvent.of(id, now));
    }

    public void requestReturn(String reason, Instant now) {
        if (status == OrderStatus.DELIVERED && !now.isBefore(deliveredAt.plus(RETURN_WINDOW))) {
            throw new ReturnWindowExpiredException(RETURN_WINDOW);
        }
        transitionTo(OrderStatus.RETURN_REQUESTED, now, reason, null);
    }

    /** Đã nhận lại hàng trả. Khách đã trả tiền (thẻ hoặc COD) nên phải hoàn tiền. */
    public void markReturned(Instant now) {
        transitionTo(OrderStatus.RETURNED, now, "returned", null);
        this.refundRequired = true;
        registerEvent(OrderReturnedEvent.of(id, now));
    }

    /**
     * Đơn này có phải của tài khoản {@code accountId} không (FR-ORD-04). Đơn guest không của tài
     * khoản nào, kể cả khi trùng email (BD-15).
     */
    public boolean isPlacedBy(UUID accountId) {
        return customerId != null && customerId.equals(accountId);
    }

    /** Cho người đặt xem lại đơn qua cookie mà không cần đăng nhập (M3 plan D-10). */
    public void grantGuestAccess(String tokenHash) {
        this.accessTokenHash = Preconditions.requireNotBlank(tokenHash, "tokenHash");
    }

    /**
     * Token băm ra {@code tokenHash} có mở được đơn này lúc {@code now} không: phải khớp băm đã cấp
     * và còn trong {@link #GUEST_ACCESS_WINDOW} kể từ lúc đặt.
     */
    public boolean isViewableWith(String tokenHash, Instant now) {
        if (accessTokenHash == null || tokenHash == null) {
            return false;
        }
        // So sánh thời gian hằng định: không để đoán dần từng ký tự qua độ trễ.
        boolean matches =
                MessageDigest.isEqual(
                        accessTokenHash.getBytes(StandardCharsets.US_ASCII),
                        tokenHash.getBytes(StandardCharsets.US_ASCII));
        return matches && now.isBefore(placedAt.plus(GUEST_ACCESS_WINDOW));
    }

    public List<StatusChange> getHistory() {
        return Collections.unmodifiableList(history);
    }

    private void transitionTo(OrderStatus target, Instant now, String note, UUID by) {
        if (!status.canTransitionTo(target)) {
            throw new InvalidOrderTransitionException(status, target);
        }
        history.add(new StatusChange(status, target, now, note, by));
        status = target;
    }
}
