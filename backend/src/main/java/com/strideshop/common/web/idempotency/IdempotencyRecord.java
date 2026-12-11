package com.strideshop.common.web.idempotency;

/**
 * Một dòng {@code common.idempotency_key}. Các trường {@code response*} là {@code null} khi {@code
 * done = false}.
 */
public record IdempotencyRecord(
        String requestHash,
        boolean done,
        Integer responseStatus,
        String responseContentType,
        String responseLocation,
        String responseBody) {}
