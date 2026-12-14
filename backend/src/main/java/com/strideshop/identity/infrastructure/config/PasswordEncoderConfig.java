package com.strideshop.identity.infrastructure.config;

import java.util.Map;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * BCrypt cost 12 (NFR-SEC-01, docs/08 §1): mỗi lần băm khoảng 2^12 vòng, đủ chậm để dò từng mật
 * khẩu là đắt. {@link DelegatingPasswordEncoder} ghi tên thuật toán vào đầu bản băm ({@code
 * {bcrypt}…}): sau này đổi sang Argon2 thì bản băm cũ vẫn kiểm được.
 */
@Configuration
public class PasswordEncoderConfig {

    static final int BCRYPT_COST = 12;

    @Bean
    PasswordEncoder passwordEncoder() {
        return new DelegatingPasswordEncoder(
                "bcrypt", Map.of("bcrypt", new BCryptPasswordEncoder(BCRYPT_COST)));
    }
}
