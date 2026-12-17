package com.strideshop.common.web.response;

/** Vỏ chung cho response không phân trang: {@code { "data": ... }}. */
public record UIApiResponse<T>(T data) {

    public static <T> UIApiResponse<T> of(T data) {
        return new UIApiResponse<>(data);
    }
}
