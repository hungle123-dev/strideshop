package com.strideshop.common.domain.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Chuỗi bí mật phát cho trình duyệt giữ trong cookie: quyền xem đơn của guest ({@code
 * order_access}), phiên đăng nhập ({@code refresh_token}). 32 byte ngẫu nhiên (256 bit, không đoán
 * được); DB chỉ lưu SHA-256, đọc được DB cũng không dựng lại được token.
 */
public final class SecretTokens {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int TOKEN_BYTES = 32;

    private SecretTokens() {}

    /** Token mới, base64url không đệm: 43 ký tự, dùng thẳng làm giá trị cookie. */
    public static String newToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** SHA-256 hex (64 ký tự) của token. */
    public static String hash(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is always available", e);
        }
    }
}
