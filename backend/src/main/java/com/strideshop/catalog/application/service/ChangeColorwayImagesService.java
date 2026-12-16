package com.strideshop.catalog.application.service;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.strideshop.catalog.application.dto.AdminProductView;
import com.strideshop.catalog.application.dto.ChangeColorwayImagesCommand;
import com.strideshop.catalog.application.dto.StoredImage;
import com.strideshop.catalog.application.port.driven.ImageStoragePort;
import com.strideshop.catalog.application.port.driven.ProductRepositoryPort;
import com.strideshop.catalog.application.port.driving.ChangeColorwayImagesUseCase;
import com.strideshop.catalog.domain.exception.ColorwayNotFoundException;
import com.strideshop.catalog.domain.exception.ImageNotUploadedException;
import com.strideshop.catalog.domain.exception.InvalidImageException;
import com.strideshop.catalog.domain.model.Colorway;
import com.strideshop.catalog.domain.model.ImageFormat;
import com.strideshop.catalog.domain.model.ImageKey;
import com.strideshop.catalog.domain.model.Product;

import lombok.RequiredArgsConstructor;

/**
 * Gắn, bỏ, xếp lại ảnh của một colorway (ADM-02). Ảnh mới được kiểm trong kho <b>trước</b> khi mở
 * transaction, để không giữ kết nối DB trong lúc chờ mạng. Giữa hai bước có người khác sửa sản phẩm
 * thì {@code version} không khớp nữa và lần sửa này bị từ chối.
 *
 * <p>Ảnh bị bỏ vẫn nằm trong kho: đơn hàng cũ chụp lại URL của nó.
 */
@Service
@RequiredArgsConstructor
public class ChangeColorwayImagesService implements ChangeColorwayImagesUseCase {

    private final ProductRepositoryPort products;
    private final ImageStoragePort storage;
    private final ProductEditor editor;
    private final TransactionTemplate transaction;

    @Override
    public AdminProductView execute(ChangeColorwayImagesCommand command) {
        UUID colorwayId = command.colorwayId();
        Product product =
                products.findIdByColorwayId(colorwayId)
                        .flatMap(products::findById)
                        .orElseThrow(() -> new ColorwayNotFoundException(colorwayId));
        List<String> attached = imagesOf(product, colorwayId);
        command.images().stream()
                .filter(url -> !attached.contains(url))
                .forEach(this::requireUploadedImage);

        return transaction.execute(
                status ->
                        editor.edit(
                                product.getId(),
                                command.version(),
                                command.adminId(),
                                "images-changed",
                                p -> p.changeColorwayImages(colorwayId, command.images())));
    }

    private static List<String> imagesOf(Product product, UUID colorwayId) {
        return product.getColorways().stream()
                .filter(colorway -> colorway.getId().equals(colorwayId))
                .findFirst()
                .map(Colorway::getImages)
                .orElseThrow(() -> new ColorwayNotFoundException(colorwayId));
    }

    /** Chỉ hỏi kho ảnh của mình bằng tên đã qua kiểm; không bao giờ tải URL người dùng gửi. */
    private void requireUploadedImage(String url) {
        ImageKey key =
                ImageKey.fromUrl(url)
                        .orElseThrow(
                                () -> new InvalidImageException("Not an uploaded image: " + url));
        StoredImage file = storage.find(key).orElseThrow(() -> new ImageNotUploadedException(url));
        if (file.sizeBytes() > ImageFormat.MAX_BYTES) {
            throw new InvalidImageException("Image " + url + " is larger than 5 MB");
        }
        if (!key.getFormat().matches(file.head())) {
            throw new InvalidImageException(
                    "The content of " + url + " is not " + key.getFormat().getContentType());
        }
    }
}
