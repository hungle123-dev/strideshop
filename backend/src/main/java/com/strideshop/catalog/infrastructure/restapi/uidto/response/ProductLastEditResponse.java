package com.strideshop.catalog.infrastructure.restapi.uidto.response;

import java.time.Instant;

import com.strideshop.catalog.application.dto.ProductLastEditView;

/**
 * @param email {@code null} khi chưa ai sửa từ lúc tạo
 */
public record ProductLastEditResponse(String email, Instant at) {

    public static ProductLastEditResponse from(ProductLastEditView view) {
        return new ProductLastEditResponse(view.email(), view.at());
    }
}
