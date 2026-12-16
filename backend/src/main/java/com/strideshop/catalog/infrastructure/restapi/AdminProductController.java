package com.strideshop.catalog.infrastructure.restapi;

import java.security.Principal;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

import org.springframework.data.domain.Page;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.strideshop.catalog.application.dto.AdminProductFilter;
import com.strideshop.catalog.application.dto.AdminProductSummaryView;
import com.strideshop.catalog.application.dto.AdminProductView;
import com.strideshop.catalog.application.port.driving.AddColorwayUseCase;
import com.strideshop.catalog.application.port.driving.AddSkuUseCase;
import com.strideshop.catalog.application.port.driving.AdminProductQueryUseCase;
import com.strideshop.catalog.application.port.driving.ChangeProductStatusUseCase;
import com.strideshop.catalog.application.port.driving.CreateProductUseCase;
import com.strideshop.catalog.application.port.driving.EditColorwayUseCase;
import com.strideshop.catalog.application.port.driving.EditProductUseCase;
import com.strideshop.catalog.application.port.driving.EditSkuUseCase;
import com.strideshop.catalog.domain.model.ProductStatus;
import com.strideshop.catalog.infrastructure.restapi.uidto.AddColorwayRequest;
import com.strideshop.catalog.infrastructure.restapi.uidto.AddSkuRequest;
import com.strideshop.catalog.infrastructure.restapi.uidto.ChangeProductStatusRequest;
import com.strideshop.catalog.infrastructure.restapi.uidto.CreateProductRequest;
import com.strideshop.catalog.infrastructure.restapi.uidto.EditColorwayRequest;
import com.strideshop.catalog.infrastructure.restapi.uidto.EditProductRequest;
import com.strideshop.catalog.infrastructure.restapi.uidto.EditSkuRequest;
import com.strideshop.catalog.infrastructure.restapi.uidto.response.AdminProductResponse;
import com.strideshop.catalog.infrastructure.restapi.uidto.response.AdminProductSummaryResponse;
import com.strideshop.catalog.infrastructure.restapi.uidto.response.ProductLastEditResponse;
import com.strideshop.catalog.infrastructure.restapi.uidto.response.SkuStockResponse;
import com.strideshop.common.web.SignedInAccount;
import com.strideshop.common.web.request.UIPageRequestInput;
import com.strideshop.common.web.response.UIApiResponse;
import com.strideshop.common.web.response.UIPageResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * Admin quản lý sản phẩm, colorway, SKU (ADM-01). Chỉ {@code ADMIN} gọi được: luật ở {@code
 * SecurityConfig}. Mọi thao tác sửa trả cả sản phẩm kèm {@code version} mới. Không có DELETE: đơn
 * hàng và tồn kho còn trỏ tới SKU, nên chỉ ẩn.
 */
@Tag(name = "Admin catalog")
@SecurityRequirement(name = "accessToken")
@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
public class AdminProductController {

    private final AdminProductQueryUseCase query;
    private final CreateProductUseCase createProduct;
    private final EditProductUseCase editProduct;
    private final ChangeProductStatusUseCase changeStatus;
    private final AddColorwayUseCase addColorway;
    private final EditColorwayUseCase editColorway;
    private final AddSkuUseCase addSku;
    private final EditSkuUseCase editSku;

    @Operation(
            summary =
                    "Sản phẩm ở mọi trạng thái, sửa gần đây nhất trước; q tìm theo một phần tên"
                            + " hoặc phần đầu mã colorway")
    @GetMapping("/products")
    public ResponseEntity<UIPageResponse<AdminProductSummaryResponse>> listProducts(
            @RequestParam(required = false) ProductStatus status,
            @RequestParam(required = false) @Size(max = 100) String q,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "" + UIPageRequestInput.DEFAULT_SIZE) int pageSize) {
        UIPageRequestInput pr = UIPageRequestInput.of(page, pageSize);
        Page<AdminProductSummaryView> found =
                query.list(new AdminProductFilter(status, q), pr.getPage(), pr.getSize());
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(
                        UIPageResponse.from(
                                found.getContent().stream()
                                        .map(AdminProductSummaryResponse::from)
                                        .toList(),
                                found));
    }

    @Operation(summary = "Cả sản phẩm, gồm colorway và SKU đang ẩn")
    @GetMapping("/products/{productId}")
    public ResponseEntity<UIApiResponse<AdminProductResponse>> getProduct(
            @PathVariable UUID productId) {
        return respond(HttpStatus.OK, query.get(productId));
    }

    @Operation(
            summary =
                    "Ai sửa sản phẩm gần nhất, lúc nào; hỏi khi một lần sửa bị 409"
                            + " CONCURRENT_MODIFICATION. email trống: chưa ai sửa từ lúc tạo")
    @GetMapping("/products/{productId}/last-edit")
    public ResponseEntity<UIApiResponse<ProductLastEditResponse>> getLastEdit(
            @PathVariable UUID productId) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(UIApiResponse.of(ProductLastEditResponse.from(query.lastEdit(productId))));
    }

    @Operation(summary = "Tồn kho từng SKU của sản phẩm, gồm SKU đang ẩn")
    @GetMapping("/products/{productId}/stock")
    public ResponseEntity<UIApiResponse<List<SkuStockResponse>>> getStock(
            @PathVariable UUID productId) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(
                        UIApiResponse.of(
                                query.stock(productId).stream()
                                        .map(SkuStockResponse::from)
                                        .toList()));
    }

    @Operation(
            summary = "Tạo sản phẩm ở trạng thái DRAFT. Tên ra slug đã có: 409 PRODUCT_SLUG_TAKEN")
    @PostMapping("/products")
    public ResponseEntity<UIApiResponse<AdminProductResponse>> createProduct(
            Principal caller, @Valid @RequestBody CreateProductRequest request) {
        return respond(HttpStatus.CREATED, createProduct.execute(request.toCommand(admin(caller))));
    }

    @Operation(
            summary =
                    "Thay thông tin chung; slug giữ nguyên. Người khác đã sửa sản phẩm (kể cả"
                            + " colorway, SKU) sau version này: 409 CONCURRENT_MODIFICATION")
    @PutMapping("/products/{productId}")
    public ResponseEntity<UIApiResponse<AdminProductResponse>> editProduct(
            Principal caller,
            @PathVariable UUID productId,
            @Valid @RequestBody EditProductRequest request) {
        return respond(
                HttpStatus.OK, editProduct.execute(request.toCommand(admin(caller), productId)));
    }

    @Operation(
            summary =
                    "Đưa ra bán, từ DRAFT hoặc ARCHIVED. Chưa có colorway nào đủ ảnh và size: 409"
                            + " PRODUCT_NOT_PUBLISHABLE; có colorway đang hiện mà thiếu: 409"
                            + " COLORWAY_NOT_READY")
    @PostMapping("/products/{productId}/publish")
    public ResponseEntity<UIApiResponse<AdminProductResponse>> publishProduct(
            Principal caller,
            @PathVariable UUID productId,
            @Valid @RequestBody ChangeProductStatusRequest request) {
        return respond(
                HttpStatus.OK, changeStatus.publish(request.toCommand(admin(caller), productId)));
    }

    @Operation(summary = "Ngừng bán: ẩn khỏi cửa hàng, đơn đã đặt không đổi. Publish lại được")
    @PostMapping("/products/{productId}/archive")
    public ResponseEntity<UIApiResponse<AdminProductResponse>> archiveProduct(
            Principal caller,
            @PathVariable UUID productId,
            @Valid @RequestBody ChangeProductStatusRequest request) {
        return respond(
                HttpStatus.OK, changeStatus.archive(request.toCommand(admin(caller), productId)));
    }

    @Operation(
            summary =
                    "Thêm colorway; sản phẩm đang bán thì colorway mới bị ẩn. Mã đã dùng: 409"
                            + " DUPLICATE_COLORWAY")
    @PostMapping("/products/{productId}/colorways")
    public ResponseEntity<UIApiResponse<AdminProductResponse>> addColorway(
            Principal caller,
            @PathVariable UUID productId,
            @Valid @RequestBody AddColorwayRequest request) {
        return respond(
                HttpStatus.CREATED,
                addColorway.execute(request.toCommand(admin(caller), productId)));
    }

    @Operation(
            summary =
                    "Sửa màu, giá, badge, ẩn/hiện colorway; mã giữ nguyên. Hiện ra khi đang bán mà"
                            + " chưa có ảnh hay size: 409 COLORWAY_NOT_READY")
    @PutMapping("/colorways/{colorwayId}")
    public ResponseEntity<UIApiResponse<AdminProductResponse>> editColorway(
            Principal caller,
            @PathVariable UUID colorwayId,
            @Valid @RequestBody EditColorwayRequest request) {
        return respond(
                HttpStatus.OK, editColorway.execute(request.toCommand(admin(caller), colorwayId)));
    }

    @Operation(
            summary =
                    "Thêm size cho colorway, tồn kho bắt đầu từ 0. Trùng size: 409 DUPLICATE_SIZE")
    @PostMapping("/colorways/{colorwayId}/skus")
    public ResponseEntity<UIApiResponse<AdminProductResponse>> addSku(
            Principal caller,
            @PathVariable UUID colorwayId,
            @Valid @RequestBody AddSkuRequest request) {
        return respond(
                HttpStatus.CREATED, addSku.execute(request.toCommand(admin(caller), colorwayId)));
    }

    @Operation(summary = "Ẩn/hiện một SKU; đơn và tồn kho của nó không đổi")
    @PutMapping("/skus/{skuId}")
    public ResponseEntity<UIApiResponse<AdminProductResponse>> editSku(
            Principal caller,
            @PathVariable UUID skuId,
            @Valid @RequestBody EditSkuRequest request) {
        return respond(HttpStatus.OK, editSku.execute(request.toCommand(admin(caller), skuId)));
    }

    private static UUID admin(Principal caller) {
        return SignedInAccount.idOf(caller);
    }

    private static ResponseEntity<UIApiResponse<AdminProductResponse>> respond(
            HttpStatus status, AdminProductView view) {
        return ResponseEntity.status(status)
                .cacheControl(CacheControl.noStore())
                .body(UIApiResponse.of(AdminProductResponse.from(view)));
    }
}
