package com.strideshop.ordering.application.service;

import org.springframework.stereotype.Service;

import com.strideshop.ordering.application.dto.PaymentEventCommand;
import com.strideshop.ordering.application.port.driven.PaymentGatewayPort;
import com.strideshop.ordering.application.port.driving.HandlePaymentEventUseCase;
import com.strideshop.ordering.application.service.CardPaymentRecorder.Outcome;
import com.strideshop.ordering.application.service.CardPaymentRecorder.PaymentConfirmation;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Điều phối sự kiện thanh toán (ORD-06). Bản thân <b>không</b> mở transaction: phần ghi DB nằm ở
 * {@link CardPaymentRecorder} (mỗi bước một transaction ngắn), còn lời gọi cổng thanh toán (hoàn
 * tiền) nằm giữa hai transaction đó, không giữ khóa hay connection khi chờ mạng (G4.06).
 *
 * <ul>
 *   <li>{@code FAILED}: chỉ ghi log mã lỗi; đơn vẫn chờ, khách thử lại trên cùng PaymentIntent tới
 *       khi hết hạn (BD-14).
 *   <li>{@code SUCCEEDED}: {@link CardPaymentRecorder#confirm}. Đơn đã {@code EXPIRED}/{@code
 *       CANCELLED} (tiền về muộn, BD-11, ADR-0010) thì hoàn toàn bộ qua cổng rồi mới ghi {@code
 *       REFUNDED}. Cổng lỗi lúc hoàn → ném lỗi, cổng gửi lại sự kiện, lần sau hoàn lại (cổng không
 *       hoàn hai lần nhờ idempotency key).
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class HandlePaymentEventService implements HandlePaymentEventUseCase {

    private final CardPaymentRecorder recorder;
    private final PaymentGatewayPort gateway;

    @Override
    public void handle(PaymentEventCommand command) {
        switch (command.kind()) {
            case FAILED ->
                    log.info(
                            "payment.failed ref={} code={} event={}",
                            command.providerRef(),
                            command.failureCode(),
                            command.eventId());
            case SUCCEEDED -> succeeded(command);
        }
    }

    private void succeeded(PaymentEventCommand command) {
        PaymentConfirmation result =
                recorder.confirm(command.eventId(), command.eventType(), command.providerRef());
        if (result.outcome() == Outcome.REFUND_REQUIRED) {
            log.warn(
                    "payment.late order={} ref={}: order already ended, refunding in full",
                    result.orderNumber(),
                    command.providerRef());
            gateway.refundPaymentIntent(result.orderNumber(), command.providerRef());
            recorder.recordRefund(command.providerRef());
        }
    }
}
