package com.strideshop.ordering.domain.model;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.strideshop.common.domain.util.Preconditions;

/**
 * Mã đơn dễ đọc {@code SS-YYYY-NNNNNN} cho khách và nhân viên (FR-ORD-01), tách khỏi id kỹ thuật;
 * số thứ tự lấy từ sequence DB theo năm (M3).
 */
public record OrderNumber(String value) {

    public static final long MAX_SEQUENCE = 999_999;

    private static final Pattern FORMAT = Pattern.compile("SS-(\\d{4})-(\\d{6})");

    public OrderNumber {
        Preconditions.requireNonNull(value, "value");
        Matcher m = FORMAT.matcher(value);
        if (!m.matches()) {
            throw new IllegalArgumentException(
                    "Order number must look like SS-2026-000123: " + value);
        }
        validate(Integer.parseInt(m.group(1)), Long.parseLong(m.group(2)));
    }

    public static OrderNumber of(int year, long sequence) {
        validate(year, sequence);
        return new OrderNumber(String.format(Locale.ROOT, "SS-%04d-%06d", year, sequence));
    }

    /** Đọc mã khách gõ vào, ví dụ ô tra cứu đơn ({@code " ss-2026-000123 "}). */
    public static OrderNumber parse(String raw) {
        Preconditions.requireNonNull(raw, "raw");
        return new OrderNumber(raw.strip().toUpperCase(Locale.ROOT));
    }

    public int year() {
        return Integer.parseInt(value.substring(3, 7));
    }

    public long sequence() {
        return Long.parseLong(value.substring(8));
    }

    @Override
    public String toString() {
        return value;
    }

    private static void validate(int year, long sequence) {
        if (year < 2000 || year > 9999) {
            throw new IllegalArgumentException("Year out of range: " + year);
        }
        if (sequence < 1 || sequence > MAX_SEQUENCE) {
            throw new IllegalArgumentException(
                    "Sequence must be 1.." + MAX_SEQUENCE + ": " + sequence);
        }
    }
}
