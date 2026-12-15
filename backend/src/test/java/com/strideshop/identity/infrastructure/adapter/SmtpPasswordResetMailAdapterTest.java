package com.strideshop.identity.infrastructure.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import com.strideshop.common.domain.model.Email;
import com.strideshop.identity.infrastructure.config.AuthProperties;

@ExtendWith(OutputCaptureExtension.class)
class SmtpPasswordResetMailAdapterTest {

    private static final Email AN = new Email("an@example.com");
    private static final String TOKEN = "abc_DEF-123";

    private final JavaMailSender sender = mock(JavaMailSender.class);
    private final AuthProperties properties = new AuthProperties();
    private final SmtpPasswordResetMailAdapter adapter =
            new SmtpPasswordResetMailAdapter(sender, properties);

    @Test
    void sends_aVietnameseEmail_withTheLinkToTheConfiguredWeb() {
        properties.getPasswordReset().setLinkBase("https://shop.example");
        properties.getPasswordReset().setMailFrom("StrideShop <no-reply@shop.example>");

        adapter.sendResetLink(AN, TOKEN);

        ArgumentCaptor<SimpleMailMessage> sent = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(sender).send(sent.capture());
        SimpleMailMessage message = sent.getValue();
        assertThat(message.getTo()).containsExactly("an@example.com");
        assertThat(message.getFrom()).isEqualTo("StrideShop <no-reply@shop.example>");
        assertThat(message.getSubject()).isEqualTo("Đặt lại mật khẩu StrideShop");
        assertThat(message.getText())
                .contains("https://shop.example/reset-password#token=" + TOKEN)
                .contains("30 phút");
    }

    @ParameterizedTest
    @ValueSource(
            strings = {"https://shop.example", "https://shop.example/", "https://shop.example//"})
    void trailingSlashes_doNotDoubleUp(String base) {
        properties.getPasswordReset().setLinkBase(base);

        assertThat(adapter.link(TOKEN))
                .isEqualTo("https://shop.example/reset-password#token=" + TOKEN);
    }

    @Test
    void mailServerDown_isLogged_withoutTheTokenOrTheAddress(CapturedOutput output) {
        doThrow(new MailSendException("could not send to an@example.com"))
                .when(sender)
                .send(any(SimpleMailMessage.class));

        assertThatCode(() -> adapter.sendResetLink(AN, TOKEN)).doesNotThrowAnyException();

        assertThat(output)
                .contains("password.reset-mail.failed error=MailSendException")
                .doesNotContain(TOKEN)
                .doesNotContain("an@example.com");
    }

    @Test
    void sent_isLogged_withoutTheTokenOrTheAddress(CapturedOutput output) {
        adapter.sendResetLink(AN, TOKEN);

        assertThat(output)
                .contains("password.reset-mail.sent")
                .doesNotContain(TOKEN)
                .doesNotContain("an@example.com");
    }
}
