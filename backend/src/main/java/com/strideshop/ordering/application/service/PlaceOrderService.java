package com.strideshop.ordering.application.service;

import java.time.Clock;
import java.time.Instant;
import java.util.Currency;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.cart.application.port.driving.RemovePurchasedItemsUseCase;
import com.strideshop.common.application.dto.MoneyView;
import com.strideshop.common.domain.event.DomainEventPublisher;
import com.strideshop.common.domain.model.Money;
import com.strideshop.common.domain.util.SecretTokens;
import com.strideshop.inventory.application.dto.ReservationView;
import com.strideshop.inventory.application.dto.ReserveStockCommand;
import com.strideshop.inventory.application.port.driving.CommitReservationUseCase;
import com.strideshop.inventory.application.port.driving.LockStockUseCase;
import com.strideshop.inventory.application.port.driving.ReserveStockUseCase;
import com.strideshop.ordering.application.dto.CheckoutLineView;
import com.strideshop.ordering.application.dto.CheckoutQuoteView;
import com.strideshop.ordering.application.dto.PlaceOrderCommand;
import com.strideshop.ordering.application.dto.PlacedOrderView;
import com.strideshop.ordering.application.dto.QuoteCheckoutCommand;
import com.strideshop.ordering.application.port.driven.OrderNumberPort;
import com.strideshop.ordering.application.port.driven.OrderRepositoryPort;
import com.strideshop.ordering.application.port.driven.PlacedOrderReceiptPort;
import com.strideshop.ordering.application.port.driving.PlaceOrderUseCase;
import com.strideshop.ordering.application.port.driving.QuoteCheckoutUseCase;
import com.strideshop.ordering.domain.exception.CartChangedException;
import com.strideshop.ordering.domain.exception.PriceChangedException;
import com.strideshop.ordering.domain.model.Order;
import com.strideshop.ordering.domain.model.OrderCharges;
import com.strideshop.ordering.domain.model.OrderLine;
import com.strideshop.ordering.domain.model.PaymentMethod;
import com.strideshop.payment.application.dto.OpenPaymentCommand;
import com.strideshop.payment.application.port.driving.OpenPaymentUseCase;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Đặt đơn (ORD-03, ORD-05, ORD-07, REV-07; FR-CHK-01..03, FR-CHK-09, FR-ORD-01..03).
 *
 * <p>Mọi bước chạy trong <b>một transaction</b> và chỉ đụng tới DB. Bước nào ném lỗi (giỏ rỗng, giỏ
 * vừa đổi, hết hàng, …) thì cả transaction rollback: không lượt giữ hàng nào, không đơn nào, giỏ
 * còn nguyên. Nhờ vậy không cần viết code "hoàn tác" cho từng bước.
 *
 * <ol>
 *   <li>Tính lại tiền ở server từ giỏ hiện tại (FR-CHK-09) — client không gửi giá. Rồi so hai điều
 *       kiện khách đã thấy, mỗi cái một bài toán (REV-07 §1): giỏ vẫn ở phiên bản lúc báo giá
 *       ({@link CartChangedException}, B-3), và tổng tiền vẫn như khách đã thấy ({@link
 *       PriceChangedException}, BD-12). Giỏ không lưu giá (BD-08) nên giá đổi không làm đổi phiên
 *       bản giỏ: cần cả hai.
 *   <li>Khóa dòng tồn kho của mọi SKU, theo một thứ tự, rồi mới lấy mã đơn (xem chú thích ở bước 2
 *       trong code).
 *   <li>Chụp lại dòng hàng và tiền thành {@link OrderLine}, {@link OrderCharges} (FR-ORD-02).
 *   <li>Lấy mã đơn (ORD-12) rồi {@link Order#place}: COD tự sang {@code CONFIRMED_COD}, thẻ ở
 *       {@code PENDING_PAYMENT}.
 *   <li>Giữ hàng tất cả hoặc không cho id của đơn (FR-CHK-02/03). Thiếu hàng → {@code
 *       StockShortageException} → rollback.
 *   <li>Lưu đơn.
 *   <li><b>Trừ hàng đã đặt khỏi giỏ</b> (Q-2): một phần kết quả của chính việc đặt đơn, nên cùng
 *       commit. Tab khác vừa sửa giỏ, hoặc vừa đặt chính giỏ này, thì khóa lạc quan của giỏ hỏng →
 *       {@link CartChangedException}: hai tab không bao giờ ra hai đơn từ một giỏ.
 *   <li>COD: trừ kho ngay (M3 plan D-12). Thẻ: mở thanh toán ở module payment (ADR-0012), giữ hàng
 *       15 phút tới khi thanh toán thành công (ORD-06) hoặc hết hạn (ORD-07).
 *   <li>Phát domain event. Email và đếm số đã bán là phản ứng phụ, không ai đứng chờ: chạy sau
 *       commit qua outbox (ADR-0014).
 *   <li>Giữ lại câu trả lời cho {@code Idempotency-Key}, cùng commit với đơn (TD-14).
 * </ol>
 *
 * <p>Không gọi cổng thanh toán ở đây: chờ mạng trong transaction sẽ giữ khóa dòng tồn kho vừa giữ,
 * mọi người mua cùng SKU phải xếp hàng (G4.06).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PlaceOrderService implements PlaceOrderUseCase {

    private final QuoteCheckoutUseCase quoteCheckout;
    private final OrderNumberPort orderNumbers;
    private final ReserveStockUseCase reserveStock;
    private final CommitReservationUseCase commitReservation;
    private final LockStockUseCase lockStock;
    private final OrderRepositoryPort orders;
    private final RemovePurchasedItemsUseCase purchasedItems;
    private final OpenPaymentUseCase openPayment;
    private final DomainEventPublisher events;
    private final PlacedOrderReceiptPort receipts;
    private final Clock clock;

    @Override
    @Transactional
    public PlacedOrderView place(PlaceOrderCommand command) {
        Instant now = Instant.now(clock);
        // 1. Server tự tính: giỏ rỗng / hàng ngừng bán thì lỗi ngay ở đây, chưa đụng tới kho.
        CheckoutQuoteView quote =
                quoteCheckout.quote(
                        new QuoteCheckoutCommand(
                                command.customerId(), command.cartId(), command.shippingMethod()));
        // B-3: đúng giỏ khách đã xem. Tổng tiền không thay được phép so này: đổi size cùng giá thì
        // tổng giữ nguyên mà giỏ đã khác.
        if (quote.cartVersion() == null || quote.cartVersion() != command.expectedCartVersion()) {
            throw new CartChangedException(command.cartId());
        }
        Currency currency = Currency.getInstance(quote.total().currency());
        Money total = money(quote.total(), currency);
        // BD-12: chỉ tính đúng số tiền khách đã thấy và bấm đồng ý. Khác thì dừng ở đây, chưa giữ
        // hàng; khách xem lại báo giá rồi đặt lại với tổng mới.
        if (!total.equals(command.expectedTotal())) {
            throw new PriceChangedException(command.expectedTotal(), total);
        }

        // 2. Khóa trước mọi dòng tồn kho transaction này sẽ đụng, theo một thứ tự SKU, rồi mới lấy
        // mã đơn ở bước 4. Mã đơn khóa dòng bộ đếm của năm tới hết transaction (ORD-12); nếu một
        // checkout giữ bộ đếm rồi chờ dòng tồn kho mà checkout khác đang giữ trong lúc chờ bộ đếm,
        // hai bên chờ nhau mãi (deadlock). Luôn "tồn kho trước, bộ đếm sau" thì không có vòng chờ.
        // Dòng giỏ khóa sau cùng (bước 7), như mọi đường khác chạm cả kho lẫn giỏ.
        lockStock.lock(quote.lines().stream().map(CheckoutLineView::skuId).toList());

        // 3. Ảnh chụp lúc mua: giá catalog đổi sau này không ảnh hưởng đơn.
        List<OrderLine> lines =
                quote.lines().stream().map(line -> toOrderLine(line, currency)).toList();
        OrderCharges charges =
                new OrderCharges(
                        money(quote.subtotal(), currency),
                        money(quote.discount(), currency),
                        money(quote.shippingFee(), currency),
                        total);

        // 4. Đơn mới; domain tự kiểm tổng tiền khớp các dòng và đặt trạng thái theo cách trả. Từ
        // orderNumbers.next() tới commit, mọi checkout khác xếp hàng ở bộ đếm: phần sau nó chỉ còn
        // giữ hàng (dòng tồn kho đã khóa sẵn), lưu đơn và trừ kho / mở thanh toán, đều trong DB.
        Order order =
                Order.place(
                        orderNumbers.next(),
                        command.customerId(),
                        command.cartId(),
                        command.email(),
                        command.shippingAddress(),
                        lines,
                        charges,
                        command.paymentMethod(),
                        now);
        String accessToken = command.customerId() == null ? grantGuestAccess(order) : null;

        // 5. Giữ hàng tất cả hoặc không. Thiếu hàng thì ném lỗi → rollback cả transaction.
        ReservationView hold =
                reserveStock.reserve(
                        new ReserveStockCommand(
                                order.getId(),
                                lines.stream()
                                        .map(
                                                line ->
                                                        new ReserveStockCommand.Line(
                                                                line.skuId(), line.quantity()))
                                        .toList()));

        // 6. Lưu đơn (cùng transaction với lượt giữ hàng ở trên).
        Order saved = orders.save(order);

        // 7. Hàng đã đặt rời giỏ, cùng commit với đơn (Q-2).
        try {
            purchasedItems.remove(command.cartId(), quote.cartVersion(), quantitiesOf(lines));
        } catch (OptimisticLockingFailureException e) {
            throw new CartChangedException(command.cartId());
        }

        // 8. COD là đã bán: trừ kho ngay. Thẻ thì mở thanh toán, chờ tiền.
        boolean cashOnDelivery = command.paymentMethod() == PaymentMethod.COD;
        if (cashOnDelivery) {
            commitReservation.commit(saved.getId());
        } else {
            openPayment.open(
                    new OpenPaymentCommand(
                            saved.getId(), saved.getNumber().value(), saved.getCharges().total()));
        }

        // 9. Event lấy từ `order` (đối tượng đã gọi place), không phải bản `saved` dựng lại từ DB.
        events.publishAll(order.pullDomainEvents());

        log.info(
                "order.placed number={} status={} lines={}",
                saved.getNumber(),
                saved.getStatus(),
                lines.size());
        PlacedOrderView placed =
                new PlacedOrderView(
                        saved.getNumber().value(),
                        saved.getStatus(),
                        quote.total(),
                        cashOnDelivery ? null : hold.expiresAt(),
                        accessToken);

        // 10. Khách gửi lại cùng key thì nhận lại đúng câu trả lời này.
        receipts.keep(placed);
        return placed;
    }

    /**
     * Đơn guest: chỉ người nhận response này mới xem lại được (cookie order_access, D-10). Đơn của
     * tài khoản thì không cấp: đăng xuất trên máy chung, người sau không mở được đơn bằng cookie.
     */
    private static String grantGuestAccess(Order order) {
        String token = SecretTokens.newToken();
        order.grantGuestAccess(SecretTokens.hash(token));
        return token;
    }

    private static Map<UUID, Integer> quantitiesOf(List<OrderLine> lines) {
        return lines.stream()
                .collect(
                        Collectors.toUnmodifiableMap(
                                OrderLine::skuId, OrderLine::quantity, Integer::sum));
    }

    private static OrderLine toOrderLine(CheckoutLineView line, Currency currency) {
        return new OrderLine(
                line.skuId(),
                line.productName(),
                line.colorName(),
                line.sizeLabel(),
                line.imageUrl(),
                money(line.unitPrice(), currency),
                line.quantity());
    }

    private static Money money(MoneyView view, Currency currency) {
        return Money.ofMinor(view.amount(), currency);
    }
}
