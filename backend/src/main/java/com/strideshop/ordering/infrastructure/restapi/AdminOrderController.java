package com.strideshop.ordering.infrastructure.restapi;

import java.security.Principal;
import java.time.LocalDate;

import jakarta.validation.Valid;

import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.strideshop.common.web.SignedInAccount;
import com.strideshop.common.web.request.UIPageRequestInput;
import com.strideshop.common.web.response.UIApiResponse;
import com.strideshop.common.web.response.UIPageResponse;
import com.strideshop.ordering.application.dto.StaffOrderFilter;
import com.strideshop.ordering.application.dto.StaffOrderSummaryView;
import com.strideshop.ordering.application.port.driving.GetStaffOrderUseCase;
import com.strideshop.ordering.application.port.driving.ListStaffOrdersUseCase;
import com.strideshop.ordering.application.port.driving.TransitionOrderUseCase;
import com.strideshop.ordering.domain.model.OrderStatus;
import com.strideshop.ordering.infrastructure.restapi.uidto.TransitionOrderRequest;
import com.strideshop.ordering.infrastructure.restapi.uidto.response.OrderDetailResponse;
import com.strideshop.ordering.infrastructure.restapi.uidto.response.StaffOrderDetailResponse;
import com.strideshop.ordering.infrastructure.restapi.uidto.response.StaffOrderSummaryResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * Staff xử lý đơn (ORD-10). Chỉ {@code STAFF} và {@code ADMIN} gọi được: luật ở {@code
 * SecurityConfig}, không ở đây.
 */
@Tag(name = "Admin orders")
@SecurityRequirement(name = "accessToken")
@RestController
@RequestMapping("/api/v1/admin/orders")
@RequiredArgsConstructor
public class AdminOrderController {

    private final ListStaffOrdersUseCase listOrders;
    private final GetStaffOrderUseCase getOrder;
    private final TransitionOrderUseCase transitionOrder;

    @Operation(
            summary =
                    "Mọi đơn, mới nhất trước; lọc theo trạng thái và ngày đặt (from, to tính cả"
                            + " hai đầu, theo giờ cửa hàng); q khớp đúng mã đơn, email hoặc số"
                            + " điện thoại")
    @GetMapping
    public ResponseEntity<UIPageResponse<StaffOrderSummaryResponse>> list(
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                    LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                    LocalDate to,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "" + UIPageRequestInput.DEFAULT_SIZE) int pageSize) {
        UIPageRequestInput pr = UIPageRequestInput.of(page, pageSize);
        Page<StaffOrderSummaryView> found =
                listOrders.list(
                        StaffOrderFilter.of(status, from, to, q), pr.getPage(), pr.getSize());
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(
                        UIPageResponse.from(
                                found.getContent().stream()
                                        .map(StaffOrderSummaryResponse::from)
                                        .toList(),
                                found));
    }

    @Operation(
            summary =
                    "Chi tiết một đơn bất kỳ: những gì khách thấy, mã vận đơn, lịch sử kèm ghi chú"
                            + " nội bộ, và các bước tiếp theo được phép (nextSteps)")
    @GetMapping("/{orderNumber}")
    public ResponseEntity<UIApiResponse<StaffOrderDetailResponse>> get(
            @PathVariable String orderNumber) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(UIApiResponse.of(StaffOrderDetailResponse.from(getOrder.get(orderNumber))));
    }

    @Operation(
            summary =
                    "Chuyển đơn sang PROCESSING, SHIPPED (cần trackingNo), DELIVERED, hoặc"
                        + " CANCELLED (cần reason và from; đơn SHIPPED chỉ huỷ khi hàng đã về kho)."
                        + " Huỷ thì hàng về kho, đơn đã trả thì hoàn tiền. Không đi được từ trạng"
                        + " thái hiện tại hoặc người khác vừa đổi đơn: 409")
    @PostMapping("/{orderNumber}/transitions")
    public ResponseEntity<UIApiResponse<OrderDetailResponse>> transition(
            Principal caller,
            @PathVariable String orderNumber,
            @Valid @RequestBody TransitionOrderRequest request) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(
                        UIApiResponse.of(
                                OrderDetailResponse.from(
                                        transitionOrder.transition(
                                                request.toCommand(
                                                        orderNumber,
                                                        SignedInAccount.idOf(caller))))));
    }
}
