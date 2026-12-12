package com.strideshop.ordering.application.service;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import com.strideshop.ordering.application.dto.PaymentIntentView;
import com.strideshop.ordering.application.port.driven.PaymentGatewayPort;
import com.strideshop.ordering.application.port.driven.PaymentRepositoryPort;
import com.strideshop.ordering.application.port.driving.StartCardPaymentUseCase;
import com.strideshop.ordering.domain.exception.OrderNotPayableException;
import com.strideshop.ordering.domain.model.Order;
import com.strideshop.ordering.domain.model.OrderStatus;
import com.strideshop.ordering.domain.model.Payment;
import com.strideshop.ordering.domain.model.PaymentMethod;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * PaymentIntent cho đơn thẻ đã đặt (ORD-05). Tách khỏi đặt đơn để lời gọi cổng thanh toán nằm
 * <b>ngoài mọi transaction</b> (G4.06): chờ Stripe không giữ khóa tồn kho của ai.
 *
 * <ol>
 *   <li>Mở đơn bằng cookie ({@link GuestOrderAccess}); đơn phải là thẻ và còn {@code
 *       PENDING_PAYMENT}.
 *   <li>Đã có {@link Payment} → đọc lại PaymentIntent đó ở cổng (server không lưu {@code
 *       clientSecret}).
 *   <li>Chưa có → nhờ cổng tạo (idempotency key của cổng = id đơn, nên hai request song song ra
 *       cùng một PaymentIntent), rồi lưu {@link Payment} trong một transaction ngắn của adapter.
 *   <li>Request song song kia lưu trước → ràng buộc UNIQUE từ chối bản thứ hai; cùng PaymentIntent
 *       nên chỉ cần bỏ qua.
 * </ol>
 *
 * <p>Cổng lỗi thì đơn và lượt giữ hàng vẫn nguyên; khách gọi lại. Không ai trả tiền thì job hết hạn
 * (ORD-07) dọn đơn như mọi đơn thẻ khác.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StartCardPaymentService implements StartCardPaymentUseCase {

    private final GuestOrderAccess access;
    private final PaymentRepositoryPort payments;
    private final PaymentGatewayPort gateway;
    private final Clock clock;

    @Override
    public PaymentIntentView start(String orderNumber, String accessToken) {
        Order order = access.open(orderNumber, accessToken);
        if (order.getPaymentMethod() != PaymentMethod.CARD
                || order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            throw new OrderNotPayableException(order.getNumber().value());
        }

        Optional<Payment> existing = payments.findByOrderId(order.getId());
        if (existing.isPresent()) {
            return gateway.retrievePaymentIntent(
                    order.getNumber(), existing.get().getProviderRef());
        }

        PaymentIntentView intent =
                gateway.createPaymentIntent(
                        order.getId(), order.getNumber(), order.getCharges().total());
        try {
            payments.save(
                    Payment.start(
                            order.getId(),
                            intent.provider(),
                            intent.providerRef(),
                            order.getCharges().total(),
                            Instant.now(clock)));
        } catch (DataIntegrityViolationException e) {
            log.info("payment.start.concurrent order={} ref={}", orderNumber, intent.providerRef());
        }
        return intent;
    }
}
