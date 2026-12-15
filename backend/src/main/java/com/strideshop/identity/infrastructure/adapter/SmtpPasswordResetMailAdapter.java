package com.strideshop.identity.infrastructure.adapter;

import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import com.strideshop.common.domain.model.Email;
import com.strideshop.identity.application.port.driven.PasswordResetMailPort;
import com.strideshop.identity.infrastructure.config.AuthProperties;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Gửi link đặt lại mật khẩu qua SMTP (AUTH-03, M4 plan D-12): local là Mailpit, xem ở
 * http://localhost:8025.
 *
 * <ul>
 *   <li>{@code @Async}: response không chờ máy chủ mail. Email có tài khoản hay không thì {@code
 *       POST /auth/password/forgot} cũng trả lời nhanh như nhau.
 *   <li>Token nằm sau dấu {@code #}: trình duyệt không gửi phần đó lên server nào, nên nó không vào
 *       log truy cập của web, cũng không theo header {@code Referer} sang trang khác.
 *   <li>Không ghi link, token hay địa chỉ email ra log, kể cả khi gửi lỗi.
 * </ul>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SmtpPasswordResetMailAdapter implements PasswordResetMailPort {

    static final String SUBJECT = "Đặt lại mật khẩu StrideShop";
    static final String PAGE = "/reset-password#token=";

    private final JavaMailSender mailSender;
    private final AuthProperties properties;

    @Async
    @Override
    public void sendResetLink(Email to, String token) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(properties.getPasswordReset().getMailFrom());
        message.setTo(to.value());
        message.setSubject(SUBJECT);
        message.setText(body(link(token)));
        try {
            mailSender.send(message);
            log.info("password.reset-mail.sent");
        } catch (MailException e) {
            // Khách không nhận được thì bấm gửi lại; lỗi của JavaMail có thể chứa địa chỉ người
            // nhận.
            log.warn("password.reset-mail.failed error={}", e.getClass().getSimpleName());
        }
    }

    String link(String token) {
        String base = properties.getPasswordReset().getLinkBase();
        return base.replaceAll("/+$", "") + PAGE + token;
    }

    private static String body(String link) {
        return """
        Xin chào,

        Bạn (hoặc ai đó) vừa yêu cầu đặt lại mật khẩu cho tài khoản StrideShop gắn với email này.
        Mở link dưới đây để chọn mật khẩu mới. Link dùng được một lần, trong 30 phút:

        %s

        Đặt lại xong, mọi thiết bị đang đăng nhập sẽ bị đăng xuất.
        Nếu bạn không yêu cầu, hãy bỏ qua email này: mật khẩu của bạn không đổi.

        StrideShop
        """
                .formatted(link);
    }
}
