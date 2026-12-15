package com.strideshop.support;

import java.io.UnsupportedEncodingException;

import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.jayway.jsonpath.JsonPath;

/**
 * {@code expectedTotal} của một lần đặt đơn, lấy như web lấy (BD-12): tổng trong response {@code
 * POST /checkout/quote} của cùng người mua. Báo giá lỗi (giỏ rỗng, hàng ngừng bán) thì 0 ₫: lần đặt
 * vấp đúng lỗi đó trước khi tới bước so tổng tiền.
 */
public final class QuotedTotal {

    private QuotedTotal() {}

    /** JSON {@code {"amount": …, "currency": …}} để ghép vào body đặt đơn. */
    public static String of(MvcTestResult quote) {
        if (quote.getResponse().getStatus() != 200) {
            return money(0, "VND");
        }
        try {
            String body = quote.getResponse().getContentAsString();
            Number amount = JsonPath.read(body, "$.data.total.amount");
            String currency = JsonPath.read(body, "$.data.total.currency");
            return money(amount.longValue(), currency);
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }

    public static String money(long amount, String currency) {
        return "{\"amount\": " + amount + ", \"currency\": \"" + currency + "\"}";
    }
}
