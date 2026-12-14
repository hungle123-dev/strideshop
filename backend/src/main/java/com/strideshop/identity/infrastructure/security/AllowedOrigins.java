package com.strideshop.identity.infrastructure.security;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;

import com.strideshop.identity.domain.exception.OriginNotAllowedException;
import com.strideshop.identity.infrastructure.config.AuthProperties;

import lombok.RequiredArgsConstructor;

/**
 * Chống CSRF cho API dùng cookie đăng nhập (docs/08 §3): trình duyệt tự gắn cookie, kể cả khi lệnh
 * gửi đến từ trang web khác. Cookie {@code SameSite=Strict} đã chặn phần lớn, đây là lớp thứ hai.
 *
 * <p>Trình duyệt luôn gửi {@code Origin} khi POST và trang web không sửa được nó. Không có header
 * này nghĩa là không phải trình duyệt (curl, test), nên không có cookie của ai để lợi dụng.
 */
@Component
@RequiredArgsConstructor
public class AllowedOrigins {

    private final AuthProperties properties;

    public void check(HttpServletRequest request) {
        String origin = request.getHeader(HttpHeaders.ORIGIN);
        if (origin == null
                || properties.getAllowedOrigins().contains(origin)
                || origin.equals(ownOrigin(request))) {
            return;
        }
        throw new OriginNotAllowedException();
    }

    /** Trang do chính backend phục vụ (Swagger UI ở local). */
    private static String ownOrigin(HttpServletRequest request) {
        return request.getScheme() + "://" + request.getHeader(HttpHeaders.HOST);
    }
}
