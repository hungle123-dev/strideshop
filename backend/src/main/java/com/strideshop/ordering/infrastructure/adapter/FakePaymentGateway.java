package com.strideshop.ordering.infrastructure.adapter;

import java.util.UUID;

import com.strideshop.common.domain.model.Money;
import com.strideshop.ordering.application.dto.PaymentIntentView;
import com.strideshop.ordering.application.port.driven.PaymentGatewayPort;
import com.strideshop.ordering.domain.model.OrderNumber;
import com.strideshop.ordering.domain.model.PaymentProvider;

/**
 * Cổng giả khi không có {@code STRIPE_SECRET_KEY} (local, test, CI; M3 plan D-4). Không gọi mạng,
 * không thu tiền; id suy từ id đơn nên gọi lại cho cùng đơn ra cùng kết quả như Stripe.
 */
public class FakePaymentGateway implements PaymentGatewayPort {

    @Override
    public PaymentIntentView createPaymentIntent(
            UUID orderId, OrderNumber orderNumber, Money amount) {
        return view("pi_fake_" + orderId.toString().replace("-", ""));
    }

    @Override
    public PaymentIntentView retrievePaymentIntent(OrderNumber orderNumber, String providerRef) {
        return view(providerRef);
    }

    /** Không có tiền thật để hoàn. */
    @Override
    public void refundPaymentIntent(OrderNumber orderNumber, String providerRef) {}

    private static PaymentIntentView view(String ref) {
        return new PaymentIntentView(PaymentProvider.FAKE, ref, ref + "_secret_fake");
    }
}
