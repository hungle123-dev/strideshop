package com.strideshop.payment.application.port.driven;

import com.strideshop.payment.application.dto.ProviderAttemptRequest;
import com.strideshop.payment.application.dto.ProviderAttemptView;
import com.strideshop.payment.application.dto.ProviderPaymentStatus;
import com.strideshop.payment.application.dto.RefundOutcome;
import com.strideshop.payment.domain.model.PaymentProvider;

/**
 * Một cổng thanh toán (ADR-0012): Stripe khi có key, cổng giả khi không; MoMo sau này. Nói ngôn ngữ
 * của payment, adapter dịch sang API của cổng. Luôn được gọi <b>ngoài transaction</b> của DB
 * (G4.06): chờ mạng không được giữ khóa hay connection.
 *
 * <p>Mọi method ném {@link
 * com.strideshop.payment.domain.exception.PaymentProviderUnavailableException} khi cổng lỗi hoặc
 * không trả lời.
 */
public interface PaymentProviderPort {

    PaymentProvider provider();

    /** Tạo lần thử. Cùng {@code idempotencyKey} thì cổng trả lại đúng lần thử cũ. */
    ProviderAttemptView createAttempt(ProviderAttemptRequest request);

    /** Đọc lại lần thử đã tạo (lấy {@code clientSecret}, server không lưu). */
    ProviderAttemptView resumeAttempt(String orderNumber, String providerRef);

    /** Trạng thái hiện tại của lần thử ở cổng. */
    ProviderPaymentStatus status(String orderNumber, String providerRef);

    /**
     * Hủy lần thử để cổng không thu tiền cho nó nữa. Đã hủy rồi thì coi như hủy được. Cổng không
     * hủy chủ động được (mã QR có hạn) thì trả {@code OPEN} tới khi hạn qua.
     *
     * @return {@code CANCELED} nếu đã hủy; {@code SUCCEEDED} nếu khách vừa trả xong; {@code
     *     PROCESSING}/{@code OPEN} nếu chưa hủy được
     */
    ProviderPaymentStatus cancel(String orderNumber, String providerRef);

    /**
     * Hoàn toàn bộ tiền đã thu của lần thử (BD-11, BD-16), hoặc hỏi khoản hoàn đã tạo tới đâu. Gọi
     * lại cho cùng {@code providerRef} không hoàn lần hai: có khoản hoàn xong hoặc đang xử lý thì
     * chỉ báo trạng thái của nó; mọi khoản trước đều thất bại thì tạo khoản mới, tới một số lần.
     */
    RefundOutcome refund(String orderNumber, String providerRef);
}
