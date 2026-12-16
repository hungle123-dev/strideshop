package com.strideshop.catalog.infrastructure.restapi;

import java.security.Principal;
import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.strideshop.catalog.application.port.driving.ChangeColorwayImagesUseCase;
import com.strideshop.catalog.application.port.driving.RequestImageUploadUseCase;
import com.strideshop.catalog.infrastructure.restapi.uidto.ChangeColorwayImagesRequest;
import com.strideshop.catalog.infrastructure.restapi.uidto.RequestImageUploadRequest;
import com.strideshop.catalog.infrastructure.restapi.uidto.response.AdminProductResponse;
import com.strideshop.catalog.infrastructure.restapi.uidto.response.ImageUploadResponse;
import com.strideshop.common.web.SignedInAccount;
import com.strideshop.common.web.response.UIApiResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * Ảnh của colorway (ADM-02), ba bước: xin địa chỉ tải lên, trình duyệt {@code PUT} file thẳng vào
 * kho ảnh, rồi gửi danh sách ảnh mới của colorway.
 */
@Tag(name = "Admin catalog")
@SecurityRequirement(name = "accessToken")
@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
public class AdminProductImageController {

    private final RequestImageUploadUseCase requestUpload;
    private final ChangeColorwayImagesUseCase changeImages;

    @Operation(
            summary =
                    "Xin địa chỉ tải một ảnh lên, dùng trong 10 phút. Không phải JPEG, PNG, WebP:"
                            + " 400 INVALID_IMAGE; kho ảnh không trả lời: 503"
                            + " IMAGE_STORAGE_UNAVAILABLE")
    @PostMapping("/media/presigned-upload")
    public ResponseEntity<UIApiResponse<ImageUploadResponse>> requestImageUpload(
            @Valid @RequestBody RequestImageUploadRequest request) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(
                        UIApiResponse.of(
                                ImageUploadResponse.from(
                                        requestUpload.execute(request.toCommand()))));
    }

    @Operation(
            summary =
                    "Thay cả danh sách ảnh: thêm, bỏ, đổi thứ tự. Chưa tải file lên: 409"
                            + " IMAGE_NOT_UPLOADED; nội dung không phải ảnh, trùng: 400"
                            + " INVALID_IMAGE; bỏ hết ảnh khi đang bán: 409 COLORWAY_NOT_READY")
    @PutMapping("/colorways/{colorwayId}/images")
    public ResponseEntity<UIApiResponse<AdminProductResponse>> changeColorwayImages(
            Principal caller,
            @PathVariable UUID colorwayId,
            @Valid @RequestBody ChangeColorwayImagesRequest request) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(
                        UIApiResponse.of(
                                AdminProductResponse.from(
                                        changeImages.execute(
                                                request.toCommand(
                                                        SignedInAccount.idOf(caller),
                                                        colorwayId)))));
    }
}
