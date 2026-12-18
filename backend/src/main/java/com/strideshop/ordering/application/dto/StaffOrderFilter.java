package com.strideshop.ordering.application.dto;

import java.time.LocalDate;
import java.util.Locale;

import com.strideshop.common.domain.model.PhoneNumber;
import com.strideshop.ordering.domain.model.OrderNumber;
import com.strideshop.ordering.domain.model.OrderStatus;

/**
 * Lọc danh sách đơn cho staff (ORD-10, REV-07 U-6). Trường nào {@code null} thì không lọc theo
 * trường đó.
 *
 * <p>Ô tìm kiếm khớp <b>đúng</b> một trong ba thứ khách đọc qua điện thoại: mã đơn, email, số điện
 * thoại. Không tìm gần đúng: nhân viên cần đúng một đơn, không cần danh sách gợi ý.
 *
 * @param from ngày đặt sớm nhất, tính cả ngày đó, theo giờ cửa hàng
 * @param to ngày đặt muộn nhất, tính cả ngày đó, theo giờ cửa hàng
 * @param orderNumber mã đơn đã chuẩn hóa
 * @param email email đã chuẩn hóa (chữ thường)
 * @param phone số điện thoại dạng trong nước, như lúc lưu đơn
 * @param unmatched ô tìm kiếm có chữ nhưng không là mã đơn, email hay số điện thoại: không đơn nào
 *     khớp
 */
public record StaffOrderFilter(
        OrderStatus status,
        LocalDate from,
        LocalDate to,
        String orderNumber,
        String email,
        String phone,
        boolean unmatched) {

    public StaffOrderFilter(OrderStatus status, LocalDate from, LocalDate to) {
        this(status, from, to, null, null, null, false);
    }

    /** Đọc ô tìm kiếm {@code query} (có thể {@code null} hoặc trống) thành điều kiện lọc. */
    public static StaffOrderFilter of(
            OrderStatus status, LocalDate from, LocalDate to, String query) {
        String q = query == null ? "" : query.strip();
        if (q.isEmpty()) {
            return new StaffOrderFilter(status, from, to);
        }
        try {
            String number = OrderNumber.parse(q.toUpperCase(Locale.ROOT)).value();
            return new StaffOrderFilter(status, from, to, number, null, null, false);
        } catch (IllegalArgumentException notAnOrderNumber) {
            // thử tiếp
        }
        if (q.contains("@")) {
            return new StaffOrderFilter(
                    status, from, to, null, q.toLowerCase(Locale.ROOT), null, false);
        }
        try {
            return new StaffOrderFilter(
                    status, from, to, null, null, new PhoneNumber(q).value(), false);
        } catch (IllegalArgumentException notAPhone) {
            return new StaffOrderFilter(status, from, to, null, null, null, true);
        }
    }
}
