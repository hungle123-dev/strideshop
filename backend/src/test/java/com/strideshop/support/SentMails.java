package com.strideshop.support;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.mail.javamail.JavaMailSenderImpl;

/**
 * Stands in for the SMTP server in integration tests (AUTH-03): Spring Boot backs off its own
 * {@code JavaMailSender} when this bean exists. Messages go through the real MIME encoding, only
 * the network step is skipped. Mail is sent {@code @Async}: call {@link AsyncTasks#awaitIdle()}
 * before reading.
 */
@TestConfiguration(proxyBeanMethods = false)
public class SentMails extends JavaMailSenderImpl {

    private final List<MimeMessage> sent = new CopyOnWriteArrayList<>();

    @Override
    protected void doSend(MimeMessage[] messages, Object[] originals) {
        for (MimeMessage message : messages) {
            try {
                // what the real doSend does before the network step: sets the MIME headers
                message.saveChanges();
            } catch (MessagingException e) {
                throw new IllegalStateException(e);
            }
        }
        sent.addAll(List.of(messages));
    }

    public List<MimeMessage> all() {
        return List.copyOf(sent);
    }

    public void clear() {
        sent.clear();
    }

    public static String recipient(MimeMessage message) {
        try {
            return message.getAllRecipients()[0].toString();
        } catch (MessagingException e) {
            throw new IllegalStateException(e);
        }
    }

    public static String text(MimeMessage message) {
        try {
            return (String) message.getContent();
        } catch (MessagingException | IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
