package com.strideshop.catalog.application.dto;

import java.util.List;
import java.util.UUID;

/**
 * @param version {@code version} của sản phẩm admin đang nhìn
 * @param images cả danh sách ảnh mới, đúng thứ tự
 */
public record ChangeColorwayImagesCommand(
        UUID adminId, UUID colorwayId, long version, List<String> images) {}
