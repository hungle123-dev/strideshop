package com.strideshop.notification.infrastructure.adapter;

import java.nio.charset.StandardCharsets;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;
import org.thymeleaf.ITemplateEngine;
import org.thymeleaf.context.Context;

import com.strideshop.notification.application.dto.OrderEmail;
import com.strideshop.notification.application.port.driven.OrderMailPort;
import com.strideshop.notification.infrastructure.config.NotificationProperties;

import lombok.RequiredArgsConstructor;

/**
 * Gửi email đơn hàng qua SMTP (NOTI-01): local và staging là Mailpit (M6 plan Q-4), xem ở
 * http://localhost:8025.
 *
 * <ul>
 *   <li>Một mẫu HTML ({@code templates/mail/order-update.html}) cho cả bốn email, kèm bản chữ
 *       thường. Lời ở {@link OrderEmailContent}.
 *   <li>Không {@code @Async}: chạy trên luồng của bên nhận sự kiện, gửi không được thì ném lỗi để
 *       sự kiện quay lại sau (khác email đặt lại mật khẩu: khách bấm gửi lại được).
 *   <li>Lỗi bay ra không mang lỗi gốc: lỗi của JavaMail có thể chứa địa chỉ người nhận, mà log của
 *       bên nhận ghi cả lỗi (docs/08 §6).
 * </ul>
 */
@Component
@RequiredArgsConstructor
public class SmtpOrderMailAdapter implements OrderMailPort {

    static final String TEMPLATE = "mail/order-update";

    private final JavaMailSender mailSender;
    private final ITemplateEngine templates;
    private final NotificationProperties properties;

    @Override
    public void send(OrderEmail email) {
        OrderEmailContent content =
                OrderEmailContent.of(email, properties.getLinkBase(), properties.getSupportEmail());
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper =
                    new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
            helper.setFrom(properties.getMailFrom());
            helper.setTo(email.order().email());
            helper.setSubject(content.subject());
            helper.setText(content.text(), html(content));
            mailSender.send(message);
        } catch (MailException | MessagingException e) {
            throw new IllegalStateException(
                    "Order email for "
                            + email.order().orderNumber()
                            + " not sent: "
                            + e.getClass().getSimpleName());
        }
    }

    String html(OrderEmailContent content) {
        Context context = new Context(OrderEmailContent.VIETNAMESE);
        context.setVariable("mail", content);
        return templates.process(TEMPLATE, context);
    }
}
