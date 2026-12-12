package com.strideshop.payment.application.service;

import org.springframework.stereotype.Component;

import com.strideshop.payment.application.port.driven.PaymentProviderPort;
import com.strideshop.payment.domain.model.PaymentAttempt;

import lombok.RequiredArgsConstructor;

/**
 * Chọn cổng cho một lần thử. Hiện server chạy một cổng (Stripe, hoặc cổng giả khi không có key, M3
 * plan D-4); có cổng thứ hai (MoMo, TD-12) thì chọn theo cách trả khi tạo và theo {@code provider}
 * của lần thử khi hỏi lại, chỉ sửa ở đây.
 */
@Component
@RequiredArgsConstructor
class PaymentProviders {

    private final PaymentProviderPort provider;

    /** Cổng nhận lần thử mới. */
    PaymentProviderPort forNewAttempt() {
        return provider;
    }

    /** Server đang chạy đúng cổng đã tạo {@code attempt} (không đổi cổng từ đó tới giờ). */
    boolean serves(PaymentAttempt attempt) {
        return attempt.getProvider() == provider.provider();
    }

    /** Cổng đã tạo {@code attempt}. Server đổi cổng (ví dụ thêm key Stripe) thì không hỏi được. */
    PaymentProviderPort forAttempt(PaymentAttempt attempt) {
        if (!serves(attempt)) {
            throw new IllegalStateException(
                    "Attempt "
                            + attempt.getProviderRef()
                            + " belongs to "
                            + attempt.getProvider()
                            + " but the server runs "
                            + provider.provider());
        }
        return provider;
    }
}
