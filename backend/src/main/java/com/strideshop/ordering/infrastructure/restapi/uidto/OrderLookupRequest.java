package com.strideshop.ordering.infrastructure.restapi.uidto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Mã đơn và email lúc đặt (ORD-13). Chỉ kiểm có giá trị và độ dài: email sai định dạng là 404 như
 * email sai, không phải 400 riêng (D-8). Đi trong thân POST, không trên URL: email không nằm lại
 * trong log truy cập hay lịch sử trình duyệt.
 */
public record OrderLookupRequest(
        @NotBlank @Size(max = 32) String orderNumber, @NotBlank @Size(max = 254) String email) {}
