package com.strideshop.identity.infrastructure.config;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

import lombok.Getter;
import lombok.Setter;

/** {@code strideshop.auth.*} (AUTH-02, docs/10 §2). Không có {@code toString}: chứa bí mật. */
@Getter
@Setter
@ConfigurationProperties("strideshop.auth")
public class AuthProperties {

    /** Khóa riêng RSA dạng PKCS#8 PEM để ký access token ({@code JWT_PRIVATE_KEY}). */
    private String jwtPrivateKey = "";

    /**
     * Không có khóa thì tự sinh lúc khởi động. Chỉ bật ở local và test: mỗi instance một khóa riêng
     * thì token của máy này máy kia không nhận.
     */
    private boolean generateMissingKey;

    /** Địa chỉ của web ({@code https://…}); request dùng cookie đăng nhập chỉ được đến từ đây. */
    private List<String> allowedOrigins = List.of();

    private FirstStaff firstStaff = new FirstStaff();

    /** Tài khoản nhân viên đầu tiên (M4 plan D-14); để trống thì không tạo. */
    @Getter
    @Setter
    public static class FirstStaff {
        private String email = "";
        private String password = "";
    }
}
