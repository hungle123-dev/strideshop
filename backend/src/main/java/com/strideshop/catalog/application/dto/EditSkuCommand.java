package com.strideshop.catalog.application.dto;

import java.util.UUID;

/**
 * @param version bản của cả sản phẩm mà admin đã đọc; khác bản đang lưu thì 409
 */
public record EditSkuCommand(UUID adminId, UUID skuId, long version, boolean hidden) {}
