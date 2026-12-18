package com.strideshop.ordering.infrastructure.restapi;

import java.security.Principal;
import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.strideshop.cart.application.dto.CartOwner;
import com.strideshop.cart.application.port.driving.CartQueryUseCase;
import com.strideshop.common.web.CookieValues;
import com.strideshop.common.web.SignedInAccount;
import com.strideshop.common.web.idempotency.IdempotencyFilter;
import com.strideshop.common.web.response.UIApiResponse;
import com.strideshop.ordering.application.dto.OrderViewer;
import com.strideshop.ordering.application.dto.PlacedOrderView;
import com.strideshop.ordering.application.port.driving.CancelOrderUseCase;
import com.strideshop.ordering.application.port.driving.GetOrderUseCase;
import com.strideshop.ordering.application.port.driving.PlaceOrderUseCase;
import com.strideshop.ordering.application.port.driving.QuoteCheckoutUseCase;
import com.strideshop.ordering.application.port.driving.StartCardPaymentUseCase;
import com.strideshop.ordering.infrastructure.restapi.uidto.PlaceOrderRequest;
import com.strideshop.ordering.infrastructure.restapi.uidto.QuoteCheckoutRequest;
import com.strideshop.ordering.infrastructure.restapi.uidto.response.CheckoutQuoteResponse;
import com.strideshop.ordering.infrastructure.restapi.uidto.response.OrderDetailResponse;
import com.strideshop.ordering.infrastructure.restapi.uidto.response.PaymentIntentResponse;
import com.strideshop.ordering.infrastructure.restapi.uidto.response.PlacedOrderResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * Checkout từ giỏ của người đang gọi. Giỏ nào là của họ thì hỏi module {@code cart} ({@link
 * CartQueryUseCase#findId}), không tin thẳng cookie {@code cart_id} (CART-05). Không có giỏ thì coi
 * như giỏ rỗng (BD-07).
 */
@Tag(name = "Checkout")
@RestController
@RequestMapping("/api/v1/checkout")
@RequiredArgsConstructor
public class CheckoutController {

    private final CartQueryUseCase cartQuery;
    private final QuoteCheckoutUseCase quoteCheckout;
    private final PlaceOrderUseCase placeOrder;
    private final GetOrderUseCase getOrder;
    private final StartCardPaymentUseCase startCardPayment;
    private final CancelOrderUseCase cancelOrder;
    private final OrderAccessCookie accessCookie;

    @Operation(summary = "Tính thử tổng tiền của giỏ hiện tại: tạm tính, phí giao hàng, tổng")
    @PostMapping("/quote")
    public ResponseEntity<UIApiResponse<CheckoutQuoteResponse>> quote(
            Principal caller,
            @CookieValue(name = CookieValues.CART_ID, required = false) String cartId,
            @Valid @RequestBody QuoteCheckoutRequest request) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(
                        UIApiResponse.of(
                                CheckoutQuoteResponse.from(
                                        quoteCheckout.quote(
                                                request.toCommand(
                                                        SignedInAccount.idOf(caller),
                                                        cartOf(caller, cartId))))));
    }

    @Operation(
            summary =
                    "Đặt đơn từ giỏ hiện tại: giữ hàng tất cả hoặc không, COD xác nhận ngay, thẻ"
                        + " chờ thanh toán 15 phút (lấy PaymentIntent ở"
                        + " /orders/{orderNumber}/payment). Khách vãng lai nhận cookie order_access"
                        + " để xem lại đơn trong 1 giờ")
    @Parameter(
            name = IdempotencyFilter.HEADER,
            in = ParameterIn.HEADER,
            required = true,
            description =
                    "UUID sinh một lần cho mỗi lượt đặt; gửi lại cùng key trong 24 giờ nhận lại"
                            + " đúng response cũ (FR-CHK-05)",
            schema = @Schema(type = "string", format = "uuid"))
    @PostMapping("/orders")
    public ResponseEntity<UIApiResponse<PlacedOrderResponse>> placeOrder(
            Principal caller,
            @CookieValue(name = CookieValues.CART_ID, required = false) String cartId,
            @Valid @RequestBody PlaceOrderRequest request) {
        PlacedOrderView order =
                placeOrder.place(
                        request.toCommand(SignedInAccount.idOf(caller), cartOf(caller, cartId)));
        return PlacedOrderReply.of(order, accessCookie);
    }

    @Operation(
            summary =
                    "Đơn vừa đặt, cho trang xác nhận. Đơn của tài khoản: phải đang đăng nhập tài"
                        + " khoản đó. Đơn guest: cookie order_access, trong 1 giờ. Không có quyền"
                        + " thì 404 như không có đơn")
    @GetMapping("/orders/{orderNumber}")
    public ResponseEntity<UIApiResponse<OrderDetailResponse>> order(
            Principal caller,
            @PathVariable String orderNumber,
            @Parameter(hidden = true) @CookieValue(name = OrderAccessCookie.NAME, required = false)
                    String accessToken) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(
                        UIApiResponse.of(
                                OrderDetailResponse.from(
                                        getOrder.get(orderNumber, viewer(caller, accessToken)))));
    }

    @Operation(
            summary =
                    "PaymentIntent để nhập thẻ cho đơn thẻ vừa đặt, quyền như khi xem đơn. Gọi lại"
                        + " bao nhiêu lần cũng ra cùng PaymentIntent; cổng lỗi thì 503, thử lại")
    @PostMapping("/orders/{orderNumber}/payment")
    public ResponseEntity<UIApiResponse<PaymentIntentResponse>> startCardPayment(
            Principal caller,
            @PathVariable String orderNumber,
            @Parameter(hidden = true) @CookieValue(name = OrderAccessCookie.NAME, required = false)
                    String accessToken) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(
                        UIApiResponse.of(
                                PaymentIntentResponse.from(
                                        startCardPayment.start(
                                                orderNumber, viewer(caller, accessToken)))));
    }

    @Operation(
            summary =
                    "Bỏ đơn chưa trả tiền (Đổi cách thanh toán, Hủy): hàng về lại giỏ. Quyền như"
                        + " khi xem đơn, kể cả khách vãng lai. Đơn đã trả hoặc COD thì 409; chưa"
                        + " chắc tiền có về không thì 503, thử lại")
    @PostMapping("/orders/{orderNumber}/cancel")
    public ResponseEntity<UIApiResponse<OrderDetailResponse>> cancelUnpaid(
            Principal caller,
            @PathVariable String orderNumber,
            @Parameter(hidden = true) @CookieValue(name = OrderAccessCookie.NAME, required = false)
                    String accessToken) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(
                        UIApiResponse.of(
                                OrderDetailResponse.from(
                                        cancelOrder.cancelUnpaid(
                                                orderNumber, viewer(caller, accessToken)))));
    }

    private static OrderViewer viewer(Principal caller, String guestToken) {
        return new OrderViewer(SignedInAccount.idOf(caller), guestToken);
    }

    private UUID cartOf(Principal caller, String cartCookie) {
        UUID accountId = SignedInAccount.idOf(caller);
        UUID guestCartId = CookieValues.parseUuid(cartCookie);
        return cartQuery.findId(new CartOwner(accountId, guestCartId)).orElse(null);
    }
}
