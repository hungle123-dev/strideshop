package com.strideshop.catalog.infrastructure.restapi;

import java.security.Principal;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.strideshop.catalog.application.dto.AdminCategoryView;
import com.strideshop.catalog.application.port.driving.AdminCategoryQueryUseCase;
import com.strideshop.catalog.application.port.driving.CreateCategoryUseCase;
import com.strideshop.catalog.application.port.driving.EditCategoryUseCase;
import com.strideshop.catalog.infrastructure.restapi.uidto.CreateCategoryRequest;
import com.strideshop.catalog.infrastructure.restapi.uidto.EditCategoryRequest;
import com.strideshop.catalog.infrastructure.restapi.uidto.response.AdminCategoryResponse;
import com.strideshop.common.web.SignedInAccount;
import com.strideshop.common.web.response.UIApiResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/** Admin quản lý danh mục (ADM-01). Chỉ {@code ADMIN} gọi được: luật ở {@code SecurityConfig}. */
@Tag(name = "Admin catalog")
@SecurityRequirement(name = "accessToken")
@RestController
@RequestMapping("/api/v1/admin/categories")
@RequiredArgsConstructor
public class AdminCategoryController {

    private final AdminCategoryQueryUseCase query;
    private final CreateCategoryUseCase create;
    private final EditCategoryUseCase edit;

    @Operation(summary = "Mọi danh mục, kể cả đang ẩn; cha đứng trước con")
    @GetMapping
    public ResponseEntity<UIApiResponse<List<AdminCategoryResponse>>> listCategories() {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(
                        UIApiResponse.of(
                                query.list().stream().map(AdminCategoryResponse::from).toList()));
    }

    @Operation(
            summary =
                    "Tạo danh mục; slug ghép từ slug của cha và tên. Trùng slug: 409"
                            + " CATEGORY_SLUG_TAKEN")
    @PostMapping
    public ResponseEntity<UIApiResponse<AdminCategoryResponse>> createCategory(
            Principal caller, @Valid @RequestBody CreateCategoryRequest request) {
        return respond(
                HttpStatus.CREATED,
                create.execute(request.toCommand(SignedInAccount.idOf(caller))));
    }

    @Operation(
            summary =
                    "Sửa tên, thứ tự, ẩn/hiện; slug giữ nguyên. Ẩn thì cả cây con rời khỏi menu."
                            + " Người khác đã sửa sau version này: 409 CONCURRENT_MODIFICATION")
    @PutMapping("/{categoryId}")
    public ResponseEntity<UIApiResponse<AdminCategoryResponse>> editCategory(
            Principal caller,
            @PathVariable UUID categoryId,
            @Valid @RequestBody EditCategoryRequest request) {
        return respond(
                HttpStatus.OK,
                edit.execute(request.toCommand(SignedInAccount.idOf(caller), categoryId)));
    }

    private static ResponseEntity<UIApiResponse<AdminCategoryResponse>> respond(
            HttpStatus status, AdminCategoryView view) {
        return ResponseEntity.status(status)
                .cacheControl(CacheControl.noStore())
                .body(UIApiResponse.of(AdminCategoryResponse.from(view)));
    }
}
