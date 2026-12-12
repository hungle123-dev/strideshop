package com.strideshop.payment.application.service;

import org.springframework.stereotype.Service;

import com.strideshop.payment.application.dto.ProviderEventCommand;
import com.strideshop.payment.application.port.driving.HandleProviderEventUseCase;
import com.strideshop.payment.domain.model.PaymentConfirmation;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Điều phối sự kiện cổng (ORD-06). Bản thân <b>không</b> mở transaction: phần ghi DB ở {@link
 * PaymentRecorder}, lời gọi cổng (hoàn tiền) nằm giữa, không giữ khóa khi chờ mạng (G4.06).
 *
 * <ul>
 *   <li>{@code FAILED}: chỉ ghi log mã lỗi; khách thử lại trên cùng lần thử tới khi hết hạn
 *       (BD-14).
 *   <li>{@code SUCCEEDED}: {@link PaymentRecorder#confirm}. Thanh toán đã hết nhận (đơn {@code
 *       EXPIRED}/{@code CANCELLED}, BD-11, ADR-0010) thì hoàn toàn bộ qua cổng rồi ghi {@code
 *       REFUNDED}.
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class HandleProviderEventService implements HandleProviderEventUseCase {

    private final PaymentRecorder recorder;
    private final LatePaymentRefunder refunder;

    @Override
    public void handle(ProviderEventCommand command) {
        switch (command.kind()) {
            case FAILED ->
                    log.info(
                            "payment.failed ref={} code={} event={}",
                            command.providerRef(),
                            command.failureCode(),
                            command.eventId());
            case SUCCEEDED -> {
                if (recorder.confirm(command.providerRef(), command).confirmation()
                        == PaymentConfirmation.REFUND_REQUIRED) {
                    refunder.refund(command.providerRef());
                }
            }
        }
    }
}
