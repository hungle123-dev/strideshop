package com.strideshop.ordering.application.service;

import java.time.Clock;
import java.time.Instant;
import java.util.Currency;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.cart.application.port.driving.ClearCartUseCase;
import com.strideshop.common.application.dto.MoneyView;
import com.strideshop.common.domain.model.Money;
import com.strideshop.inventory.application.dto.ReservationView;
import com.strideshop.inventory.application.dto.ReserveStockCommand;
import com.strideshop.inventory.application.port.driving.CommitReservationUseCase;
import com.strideshop.inventory.application.port.driving.ReserveStockUseCase;
import com.strideshop.ordering.application.dto.CheckoutLineView;
import com.strideshop.ordering.application.dto.CheckoutQuoteView;
import com.strideshop.ordering.application.dto.PaymentIntentView;
import com.strideshop.ordering.application.dto.PlaceOrderCommand;
import com.strideshop.ordering.application.dto.PlacedOrderView;
import com.strideshop.ordering.application.dto.QuoteCheckoutCommand;
import com.strideshop.ordering.application.port.driven.OrderNumberPort;
import com.strideshop.ordering.application.port.driven.OrderRepositoryPort;
import com.strideshop.ordering.application.port.driven.PaymentGatewayPort;
import com.strideshop.ordering.application.port.driven.PaymentRepositoryPort;
import com.strideshop.ordering.application.port.driving.PlaceOrderUseCase;
import com.strideshop.ordering.application.port.driving.QuoteCheckoutUseCase;
import com.strideshop.ordering.domain.model.Order;
import com.strideshop.ordering.domain.model.OrderCharges;
import com.strideshop.ordering.domain.model.OrderLine;
import com.strideshop.ordering.domain.model.Payment;
import com.strideshop.ordering.domain.model.PaymentMethod;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Đặt đơn (ORD-03, ORD-05; FR-CHK-02, FR-CHK-03, FR-CHK-06, FR-CHK-09, FR-ORD-01..03).
 *
 * <p>Mọi bước chạy trong <b>một transaction</b>. Bước nào ném lỗi (giỏ rỗng, hết hàng, …) thì cả
 * transaction rollback: không lượt giữ hàng nào, không đơn nào, giỏ còn nguyên. Nhờ vậy không cần
 * viết code "hoàn tác" cho từng bước.
 *
 * <ol>
 *   <li>Tính lại tiền ở server từ giỏ hiện tại (FR-CHK-09) — client không gửi giá.
 *   <li>Chụp lại dòng hàng và tiền thành {@link OrderLine}, {@link OrderCharges} (FR-ORD-02).
 *   <li>{@link Order#place}: COD tự sang {@code CONFIRMED_COD}, thẻ ở {@code PENDING_PAYMENT}.
 *   <li>Giữ hàng tất cả hoặc không cho id của đơn (FR-CHK-02/03). Thiếu hàng → {@code
 *       StockShortageException}, để nó bay ra cho transaction rollback.
 *   <li>Lưu đơn. Giữ hàng trước lưu đơn để lúc hết hàng khỏi tốn một lần ghi vô ích.
 *   <li>COD: trừ kho ngay (M3 plan D-12) và xóa giỏ (D-6). Thẻ: giữ hàng 15 phút, giỏ còn nguyên
 *       tới khi webhook báo đã trả (ORD-06) hoặc hết hạn (ORD-07).
 *   <li>Thẻ: nhờ cổng tạo PaymentIntent rồi lưu {@link Payment} (ORD-05). Gọi cổng là bước
 *       <b>cuối</b>, khi mọi kiểm tra trong DB đã qua, để hết hàng thì không tạo PaymentIntent
 *       thừa. Cổng lỗi → exception → rollback như trên, không có đơn treo thiếu PaymentIntent.
 * </ol>
 *
 * <p>Đổi lại, transaction (và khóa dòng tồn kho vừa giữ) kéo dài thêm một lần gọi Stripe; cổng có
 * timeout ngắn ({@code strideshop.payment.stripe.*}). Nếu Stripe đã tạo PaymentIntent mà DB commit
 * lỗi, PaymentIntent đó mồ côi: khách không bao giờ nhận được {@code clientSecret} nên không trả
 * được, Stripe không thu đồng nào.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PlaceOrderService implements PlaceOrderUseCase {

    private final QuoteCheckoutUseCase quoteCheckout;
    private final OrderNumberPort orderNumbers;
    private final ReserveStockUseCase reserveStock;
    private final CommitReservationUseCase commitReservation;
    private final OrderRepositoryPort orders;
    private final ClearCartUseCase clearCart;
    private final PaymentGatewayPort paymentGateway;
    private final PaymentRepositoryPort payments;
    private final Clock clock;

    @Override
    @Transactional
    public PlacedOrderView place(PlaceOrderCommand command) {
        // 1. Server tự tính: giỏ rỗng / hàng ngừng bán thì lỗi ngay ở đây, chưa đụng tới kho.
        CheckoutQuoteView quote =
                quoteCheckout.quote(
                        new QuoteCheckoutCommand(command.cartId(), command.shippingMethod()));

        // 2. Ảnh chụp lúc mua: giá catalog đổi sau này không ảnh hưởng đơn.
        Currency currency = Currency.getInstance(quote.total().currency());
        List<OrderLine> lines =
                quote.lines().stream().map(line -> toOrderLine(line, currency)).toList();
        OrderCharges charges =
                new OrderCharges(
                        money(quote.subtotal(), currency),
                        money(quote.discount(), currency),
                        money(quote.shippingFee(), currency),
                        money(quote.total(), currency));

        // 3. Đơn mới; domain tự kiểm tổng tiền khớp các dòng và đặt trạng thái theo cách trả.
        Order order =
                Order.place(
                        orderNumbers.next(),
                        null, // guest; member có ở M4
                        command.email(),
                        command.shippingAddress(),
                        lines,
                        charges,
                        command.paymentMethod(),
                        Instant.now(clock));
        // Chỉ người nhận response này mới xem lại được đơn (cookie order_access, D-10).
        String accessToken = OrderAccessTokens.newToken();
        order.grantGuestAccess(OrderAccessTokens.hash(accessToken));

        // 4. Giữ hàng tất cả hoặc không. Thiếu hàng thì ném lỗi → rollback cả transaction.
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

        // 5. Lưu đơn (cùng transaction với lượt giữ hàng ở trên).
        Order saved = orders.save(order);

        // 6. COD là đã bán: trừ kho ngay và dọn giỏ. Thẻ thì chờ thanh toán.
        boolean cashOnDelivery = command.paymentMethod() == PaymentMethod.COD;
        PaymentIntentView intent = null;
        if (cashOnDelivery) {
            commitReservation.commit(saved.getId());
            clearCart.clear(command.cartId());
        } else {
            // 7. Thẻ: PaymentIntent đúng bằng tổng đơn; trình duyệt dùng clientSecret để trả.
            intent =
                    paymentGateway.createPaymentIntent(
                            saved.getId(), saved.getNumber(), charges.total());
            payments.save(
                    Payment.start(
                            saved.getId(),
                            intent.provider(),
                            intent.providerRef(),
                            charges.total(),
                            Instant.now(clock)));
        }

        log.info(
                "order.placed number={} status={} lines={}",
                saved.getNumber(),
                saved.getStatus(),
                lines.size());
        return new PlacedOrderView(
                saved.getNumber().value(),
                saved.getStatus(),
                quote.total(),
                cashOnDelivery ? null : hold.expiresAt(),
                intent,
                accessToken);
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
