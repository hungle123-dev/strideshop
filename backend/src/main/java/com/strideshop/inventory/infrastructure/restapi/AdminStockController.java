package com.strideshop.inventory.infrastructure.restapi;

import java.security.Principal;
import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.strideshop.common.web.SignedInAccount;
import com.strideshop.common.web.idempotency.IdempotencyFilter;
import com.strideshop.common.web.response.UIApiResponse;
import com.strideshop.inventory.application.port.driving.AdjustStockUseCase;
import com.strideshop.inventory.infrastructure.restapi.uidto.AdjustStockRequest;
import com.strideshop.inventory.infrastructure.restapi.uidto.response.StockResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/** Admin nhập hàng, chỉnh kho (ADM-03). Chỉ {@code ADMIN}: luật ở {@code SecurityConfig}. */
@Tag(name = "Admin inventory")
@SecurityRequirement(name = "accessToken")
@RestController
@RequestMapping("/api/v1/admin/skus")
@RequiredArgsConstructor
public class AdminStockController {

    private final AdjustStockUseCase adjustStock;

    @Operation(
            summary =
                    "Thêm hoặc bớt hàng của một SKU, ghi vào sổ kho. Bớt quá số chưa giữ cho khách:"
                            + " 409 INSUFFICIENT_STOCK, không đổi gì")
    @Parameter(
            name = IdempotencyFilter.HEADER,
            in = ParameterIn.HEADER,
            required = true,
            description =
                    "UUID sinh một lần cho mỗi lần chỉnh; gửi lại cùng key trong 24 giờ nhận lại"
                            + " đúng response cũ, kho không đổi thêm",
            schema = @Schema(type = "string", format = "uuid"))
    @PostMapping("/{skuId}/stock-adjustments")
    public ResponseEntity<UIApiResponse<StockResponse>> adjustStock(
            Principal caller,
            @PathVariable UUID skuId,
            @Valid @RequestBody AdjustStockRequest request) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(
                        UIApiResponse.of(
                                StockResponse.from(
                                        adjustStock.execute(
                                                request.toCommand(
                                                        SignedInAccount.idOf(caller), skuId)))));
    }
}
