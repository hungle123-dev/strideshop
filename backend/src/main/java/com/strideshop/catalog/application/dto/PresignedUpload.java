package com.strideshop.catalog.application.dto;

import java.net.URI;
import java.time.Instant;

/** Địa chỉ tải một file lên kho ảnh: ai có nó cũng tải được, tới lúc {@code expiresAt}. */
public record PresignedUpload(URI url, Instant expiresAt) {}
