package com.strideshop.ordering.domain;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Where an order is delivered (FR-CHK-01). Copied into the order as a snapshot, so later edits to
 * the customer's address book do not change past orders.
 *
 * <p>Required: full name, phone, line1, province. Optional fields are stored as empty strings,
 * never {@code null}. The phone is normalized to Vietnamese national format ({@code +84 90…} →
 * {@code 090…}). {@link #toString()} hides personal data.
 */
public record ShippingAddress(
    String fullName,
    String phone,
    String line1,
    String line2,
    String ward,
    String district,
    String province) {

  private static final int MAX_FIELD_LENGTH = 100;
  private static final Pattern PHONE_SEPARATORS = Pattern.compile("[\\s.\\-()]");
  private static final Pattern VN_PHONE = Pattern.compile("0\\d{9,10}");

  public ShippingAddress {
    fullName = required(fullName, "fullName");
    phone = normalizePhone(required(phone, "phone"));
    line1 = required(line1, "line1");
    line2 = optional(line2, "line2");
    ward = optional(ward, "ward");
    district = optional(district, "district");
    province = required(province, "province");
  }

  private static String normalizePhone(String raw) {
    String digits = PHONE_SEPARATORS.matcher(raw).replaceAll("");
    if (digits.startsWith("+84")) {
      digits = "0" + digits.substring(3);
    } else if (digits.startsWith("84") && digits.length() >= 11) {
      digits = "0" + digits.substring(2);
    }
    if (!VN_PHONE.matcher(digits).matches()) {
      throw new IllegalArgumentException("Phone must be a Vietnamese number with 10-11 digits");
    }
    return digits;
  }

  private static String required(String value, String name) {
    Objects.requireNonNull(value, name);
    String v = optional(value, name);
    if (v.isEmpty()) {
      throw new IllegalArgumentException(name + " must not be blank");
    }
    return v;
  }

  private static String optional(String value, String name) {
    String v = value == null ? "" : value.strip();
    if (v.length() > MAX_FIELD_LENGTH) {
      throw new IllegalArgumentException(name + " must be at most " + MAX_FIELD_LENGTH + " chars");
    }
    return v;
  }

  @Override
  public String toString() {
    return "ShippingAddress[province=" + province + ", other fields hidden]";
  }
}
