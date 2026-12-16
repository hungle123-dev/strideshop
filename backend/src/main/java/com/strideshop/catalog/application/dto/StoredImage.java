package com.strideshop.catalog.application.dto;

/**
 * File đang nằm trong kho ảnh.
 *
 * @param head những byte đầu, đủ để biết loại file thật
 */
public record StoredImage(long sizeBytes, byte[] head) {}
