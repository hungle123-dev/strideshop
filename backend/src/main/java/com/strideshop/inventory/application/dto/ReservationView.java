package com.strideshop.inventory.application.dto;

import java.time.Instant;
import java.util.UUID;

/** Lượt giữ hàng vừa tạo; {@code expiresAt} để checkout báo khách còn bao lâu (FR-CHK-02). */
public record ReservationView(UUID reservationId, Instant expiresAt) {}
