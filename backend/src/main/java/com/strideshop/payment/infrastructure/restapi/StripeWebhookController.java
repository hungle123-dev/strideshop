package com.strideshop.payment.infrastructure.restapi;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.strideshop.payment.application.port.driving.HandleProviderEventUseCase;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * Stripe gọi vào đây (ORD-06). Body nhận nguyên chuỗi để kiểm chữ ký. 2xx là "đã nhận, đừng gửi
 * lại"; lỗi bất kỳ thì Stripe gửi lại (tới 3 ngày): chữ ký sai 400, chưa xử lý được (đơn chưa thấy,
 * cổng lỗi khi hoàn tiền) 5xx. Stripe không đọc body nên trả rỗng, không bọc {@code UIApiResponse}.
 */
@Tag(name = "Webhooks")
@RestController
@RequestMapping("/api/v1/webhooks")
@RequiredArgsConstructor
public class StripeWebhookController {

    private final StripeWebhookVerifier verifier;
    private final HandleProviderEventUseCase handleProviderEvent;

    @Operation(
            summary =
                    "Sự kiện Stripe: payment_intent.succeeded → đơn PAID + trừ kho;"
                            + " payment_intent.payment_failed → ghi log. Chữ ký Stripe-Signature"
                            + " sai → 400; cùng sự kiện gửi lại chỉ xử lý một lần")
    @PostMapping("/stripe")
    public ResponseEntity<Void> stripe(
            @RequestBody String payload,
            @RequestHeader(name = "Stripe-Signature", required = false) String signature) {
        verifier.verify(payload, signature).ifPresent(handleProviderEvent::handle);
        return ResponseEntity.ok().build();
    }
}
