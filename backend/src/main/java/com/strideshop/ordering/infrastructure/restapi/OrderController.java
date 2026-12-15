package com.strideshop.ordering.infrastructure.restapi;

import java.security.Principal;

import org.springframework.data.domain.Page;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.strideshop.common.web.SignedInAccount;
import com.strideshop.common.web.request.UIPageRequestInput;
import com.strideshop.common.web.response.UIApiResponse;
import com.strideshop.common.web.response.UIPageResponse;
import com.strideshop.ordering.application.dto.OrderSummaryView;
import com.strideshop.ordering.application.dto.OrderViewer;
import com.strideshop.ordering.application.port.driving.CancelOrderUseCase;
import com.strideshop.ordering.application.port.driving.GetOrderUseCase;
import com.strideshop.ordering.application.port.driving.ListCustomerOrdersUseCase;
import com.strideshop.ordering.infrastructure.restapi.uidto.response.OrderDetailResponse;
import com.strideshop.ordering.infrastructure.restapi.uidto.response.OrderSummaryResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * Đơn của tài khoản đang đăng nhập (ORD-08, FR-ORD-04), huỷ đơn (ORD-09, FR-ORD-06). Chủ đơn lấy từ
 * access token, không bao giờ từ tham số; đơn của người khác là 404 như không có.
 */
@Tag(name = "Orders")
@SecurityRequirement(name = "accessToken")
@RestController
@RequestMapping("/api/v1/orders")
@RequiredArgsConstructor
public class OrderController {

    private static final int DEFAULT_PAGE_SIZE = 10;

    private final ListCustomerOrdersUseCase listOrders;
    private final GetOrderUseCase getOrder;
    private final CancelOrderUseCase cancelOrder;

    @Operation(summary = "Các đơn của tôi, mới nhất trước")
    @GetMapping
    public ResponseEntity<UIPageResponse<OrderSummaryResponse>> list(
            Principal caller,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "" + DEFAULT_PAGE_SIZE) int pageSize) {
        UIPageRequestInput pr = UIPageRequestInput.of(page, pageSize);
        Page<OrderSummaryView> found =
                listOrders.list(SignedInAccount.idOf(caller), pr.getPage(), pr.getSize());
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(
                        UIPageResponse.from(
                                found.getContent().stream()
                                        .map(OrderSummaryResponse::from)
                                        .toList(),
                                found));
    }

    @Operation(summary = "Chi tiết một đơn của tôi; đơn của người khác thì 404 như không có")
    @GetMapping("/{orderNumber}")
    public ResponseEntity<UIApiResponse<OrderDetailResponse>> get(
            Principal caller, @PathVariable String orderNumber) {
        OrderViewer viewer = OrderViewer.customer(SignedInAccount.idOf(caller));
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(
                        UIApiResponse.of(
                                OrderDetailResponse.from(getOrder.get(orderNumber, viewer))));
    }

    @Operation(
            summary =
                    "Huỷ đơn của tôi khi chưa xử lý (PENDING_PAYMENT, PAID, CONFIRMED_COD): hàng về"
                        + " kho, đơn đã trả thì hoàn tiền (refundStatus PENDING rồi REFUNDED)."
                        + " Trạng thái khác 409; tiền của đơn thẻ còn chờ chưa rõ thì 503, thử lại")
    @PostMapping("/{orderNumber}/cancel")
    public ResponseEntity<UIApiResponse<OrderDetailResponse>> cancel(
            Principal caller, @PathVariable String orderNumber) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(
                        UIApiResponse.of(
                                OrderDetailResponse.from(
                                        cancelOrder.cancel(
                                                orderNumber, SignedInAccount.idOf(caller)))));
    }
}
