package com.strideshop.common.web.idempotency;

/**
 * Một dòng {@code common.idempotency_key}. Các trường {@code response*} là {@code null} khi {@code
 * done = false}.
 *
 * @param responseSetCookie các header {@code Set-Cookie} của response, mỗi dòng một cookie (V8);
 *     {@code null} khi không có
 */
public record IdempotencyRecord(
        String requestHash,
        boolean done,
        Integer responseStatus,
        String responseContentType,
        String responseLocation,
        String responseBody,
        String responseSetCookie) {}
