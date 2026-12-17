package com.strideshop.common.messaging.outbox;

import java.util.UUID;

/**
 * Một dòng đang chờ trong {@code common.outbox_event}.
 *
 * @param attempts số lần giao đã hỏng
 */
record OutboxEvent(UUID id, String type, String payload, String requestId, int attempts) {}
