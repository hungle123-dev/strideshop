package com.strideshop.identity.infrastructure.config;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

import com.strideshop.identity.domain.model.Role;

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

    private PasswordReset passwordReset = new PasswordReset();

    /** Tài khoản nhân viên đầu tiên (M4 plan D-14); để trống thì không tạo. */
    @Getter
    @Setter
    public static class FirstStaff {
        private String email = "";
        private String password = "";

        /** {@code STAFF} hoặc {@code ADMIN} (M5 plan D-8); giá trị khác thì app không khởi động. */
        private Role role = Role.STAFF;
    }

    /** Email quên mật khẩu (AUTH-03, M4 plan D-12). */
    @Getter
    @Setter
    public static class PasswordReset {

        /**
         * Địa chỉ của web ({@code WEB_BASE_URL}): link trong email là địa chỉ này cộng {@code
         * /reset-password}. Lấy từ cấu hình, <b>không</b> từ header {@code Host} của request: ai
         * cũng sửa được header đó, và email thật sẽ mang link tới trang của kẻ tấn công.
         */
        private String linkBase = "http://localhost:3000";

        /** Người gửi ({@code MAIL_FROM}). */
        private String mailFrom = "StrideShop <no-reply@strideshop.local>";
    }
}
