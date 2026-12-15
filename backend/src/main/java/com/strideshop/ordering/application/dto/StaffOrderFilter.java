package com.strideshop.ordering.application.dto;

import java.time.LocalDate;

import com.strideshop.ordering.domain.model.OrderStatus;

/**
 * Lọc danh sách đơn cho staff (ORD-10). Trường nào {@code null} thì không lọc theo trường đó.
 *
 * @param from ngày đặt sớm nhất, tính cả ngày đó, theo giờ cửa hàng
 * @param to ngày đặt muộn nhất, tính cả ngày đó, theo giờ cửa hàng
 */
public record StaffOrderFilter(OrderStatus status, LocalDate from, LocalDate to) {}
