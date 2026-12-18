package com.strideshop.support;

import java.io.UnsupportedEncodingException;

import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.jayway.jsonpath.JsonPath;

/**
 * Hai điều kiện khách đã thấy của một lần đặt đơn, lấy như web lấy: tổng tiền (BD-12) và phiên bản
 * giỏ (REV-07, U-1), cả hai trong response {@code POST /checkout/quote} của cùng người mua. Báo giá
 * lỗi (giỏ rỗng, hàng ngừng bán) thì 0 ₫ ở phiên bản 0: lần đặt vấp đúng lỗi đó trước khi tới bước
 * so.
 */
public final class QuotedTerms {

    private QuotedTerms() {}

    /** JSON {@code "expectedTotal": {…}, "expectedCartVersion": n} để ghép vào body đặt đơn. */
    public static String of(MvcTestResult quote) {
        if (quote.getResponse().getStatus() != 200) {
            return terms(0, "VND", 0);
        }
        try {
            String body = quote.getResponse().getContentAsString();
            Number amount = JsonPath.read(body, "$.data.total.amount");
            String currency = JsonPath.read(body, "$.data.total.currency");
            Number version = JsonPath.read(body, "$.data.cartVersion");
            return terms(amount.longValue(), currency, version.longValue());
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }

    public static String terms(long amount, String currency, long cartVersion) {
        return "\"expectedTotal\": {\"amount\": "
                + amount
                + ", \"currency\": \""
                + currency
                + "\"}, \"expectedCartVersion\": "
                + cartVersion;
    }
}
