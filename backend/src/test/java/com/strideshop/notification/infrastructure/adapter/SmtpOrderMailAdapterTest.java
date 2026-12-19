package com.strideshop.notification.infrastructure.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import jakarta.mail.internet.MimeMessage;

import org.junit.jupiter.api.Test;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

import com.strideshop.common.application.dto.MoneyView;
import com.strideshop.notification.application.dto.OrderEmail;
import com.strideshop.notification.application.dto.OrderUpdate;
import com.strideshop.notification.infrastructure.config.NotificationProperties;
import com.strideshop.ordering.application.dto.OrderEmailView;

/**
 * NOTI-01 acceptance for one email: right Vietnamese words per update, HTML a customer typed comes
 * out as text, link to the right page, a plain-text part too. Renders the real template.
 */
class SmtpOrderMailAdapterTest {

    private static final MoneyView SHOES = new MoneyView(1_830_000, "VND");
    private static final MoneyView FREE = new MoneyView(0, "VND");

    private final List<MimeMessage> sent = new ArrayList<>();
    private boolean smtpDown;
    private final JavaMailSenderImpl smtp =
            new JavaMailSenderImpl() {
                @Override
                protected void doSend(MimeMessage[] messages, Object[] originals) {
                    if (smtpDown) {
                        throw new MailSendException("Could not reach lan@example.com");
                    }
                    for (MimeMessage message : messages) {
                        try {
                            message.saveChanges(); // as the real doSend: sets the MIME headers
                        } catch (jakarta.mail.MessagingException e) {
                            throw new IllegalStateException(e);
                        }
                    }
                    sent.addAll(List.of(messages));
                }
            };
    private final SmtpOrderMailAdapter adapter =
            new SmtpOrderMailAdapter(smtp, templates(), properties());

    @Test
    void confirmedCod_saysToPayOnDelivery_inVietnamese() throws Exception {
        MimeMessage mail = send(OrderUpdate.CONFIRMED, order("Tran Thi Lan", true, "COD"), null);

        assertThat(mail.getSubject()).isEqualTo("Đã xác nhận đơn hàng SS-2026-000123");
        assertThat(mail.getAllRecipients()[0]).hasToString("lan@example.com");
        assertThat(mail.getFrom()[0].toString()).contains("no-reply@strideshop.local");
        String html = html(mail);
        assertThat(html)
                .contains("Cảm ơn bạn đã đặt hàng!")
                .contains("Chào Tran Thi Lan, chúng tôi đã nhận đơn SS-2026-000123")
                .contains("bằng tiền mặt khi nhận hàng")
                .contains("Evo Runner")
                .contains("Midnight Black · Size 42 · SL 1")
                .contains("1.830.000")
                .contains("Miễn phí")
                .contains("https://shop.example/account/orders/SS-2026-000123")
                .contains("hotro@strideshop.example")
                .doesNotContain("Nhập email nhận thư này");
        assertThat(text(mail))
                .contains("Cảm ơn bạn đã đặt hàng!")
                .contains("Xem đơn hàng: https://shop.example/account/orders/SS-2026-000123");
    }

    @Test
    void confirmedCard_saysThePaymentArrived() throws Exception {
        String html = html(send(OrderUpdate.CONFIRMED, order("Lan", true, "CARD"), null));

        assertThat(html).contains("đã nhận thanh toán").doesNotContain("tiền mặt");
    }

    @Test
    void shipped_showsTheTrackingNumber_andTheCashToPrepare() throws Exception {
        MimeMessage mail = send(OrderUpdate.SHIPPED, order("Lan", true, "COD"), "VN42");

        assertThat(mail.getSubject()).isEqualTo("Đơn hàng SS-2026-000123 đã được gửi đi");
        assertThat(html(mail)).contains("Mã vận đơn").contains("VN42").contains("Bạn nhớ chuẩn bị");
        assertThat(text(mail)).contains("Mã vận đơn: VN42");
    }

    @Test
    void delivered() throws Exception {
        MimeMessage mail = send(OrderUpdate.DELIVERED, order("Lan", true, "CARD"), null);

        assertThat(mail.getSubject()).isEqualTo("Đơn hàng SS-2026-000123 đã giao thành công");
        assertThat(html(mail)).doesNotContain("Mã vận đơn");
    }

    /** The money is on its way back, not back yet: never "đã hoàn". */
    @Test
    void cancelledAfterPaying_saysTheMoneyWillComeBack() throws Exception {
        OrderEmail email =
                new OrderEmail(OrderUpdate.CANCELLED, order("Lan", true, "CARD"), null, true);
        adapter.send(email);
        MimeMessage mail = sent.getLast();

        assertThat(mail.getSubject()).isEqualTo("Đơn hàng SS-2026-000123 đã bị hủy");
        assertThat(html(mail))
                .contains("Số tiền 1.830.000")
                .contains("sẽ được hoàn về thẻ")
                .doesNotContain("đã hoàn");
    }

    @Test
    void cancelledCod_nothingToRefund() throws Exception {
        String html = html(send(OrderUpdate.CANCELLED, order("Lan", true, "COD"), null));

        assertThat(html).contains("không có khoản nào cần hoàn");
    }

    @Test
    void guest_isSentToTheLookupPage_withTheOrderNumberFilledIn() throws Exception {
        MimeMessage mail = send(OrderUpdate.CONFIRMED, order("Lan", false, "COD"), null);

        assertThat(html(mail))
                .contains("https://shop.example/orders/lookup?number=SS-2026-000123")
                .contains("Nhập email nhận thư này để xem đơn.");
    }

    @Test
    void htmlInTheName_isShownAsText() throws Exception {
        String html =
                html(
                        send(
                                OrderUpdate.CONFIRMED,
                                order("<b>Lan</b><script>x()</script>", true, "COD"),
                                null));

        assertThat(html)
                .contains("&lt;b&gt;Lan&lt;/b&gt;&lt;script&gt;")
                .doesNotContain("<b>Lan</b>")
                .doesNotContain("<script>");
    }

    @Test
    void discount_isShownOnlyWhenThereIsOne() throws Exception {
        OrderEmailView discounted =
                new OrderEmailView(
                        "SS-2026-000123",
                        "lan@example.com",
                        "Lan",
                        true,
                        "CARD",
                        List.of(),
                        SHOES,
                        new MoneyView(100_000, "VND"),
                        new MoneyView(30_000, "VND"),
                        new MoneyView(1_760_000, "VND"));

        String html = html(send(OrderUpdate.CONFIRMED, discounted, null));

        assertThat(html).contains("Giảm giá").contains("30.000").contains("1.760.000");
        assertThat(html(send(OrderUpdate.CONFIRMED, order("Lan", true, "CARD"), null)))
                .doesNotContain("Giảm giá");
    }

    /** The event comes back later; JavaMail's message may name the customer, so it stays out. */
    @Test
    void smtpDown_fails_withoutTheAddressInTheError() {
        smtpDown = true;

        assertThatThrownBy(() -> send(OrderUpdate.CONFIRMED, order("Lan", true, "COD"), null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("SS-2026-000123")
                .hasMessageNotContaining("lan@example.com")
                .hasNoCause();
    }

    @Test
    void money_looksLikeOnTheWebsite() {
        assertThat(OrderEmailContent.money(SHOES)).isEqualTo("1.830.000\u00a0₫");
    }

    private MimeMessage send(OrderUpdate update, OrderEmailView order, String trackingNo) {
        adapter.send(new OrderEmail(update, order, trackingNo, false));
        return sent.getLast();
    }

    private static OrderEmailView order(String name, boolean forAccount, String paymentMethod) {
        return new OrderEmailView(
                "SS-2026-000123",
                "lan@example.com",
                name,
                forAccount,
                paymentMethod,
                List.of(new OrderEmailView.Line("Evo Runner", "Midnight Black", "42", 1, SHOES)),
                SHOES,
                FREE,
                FREE,
                SHOES);
    }

    private static SpringTemplateEngine templates() {
        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/");
        resolver.setSuffix(".html");
        resolver.setTemplateMode(TemplateMode.HTML);
        resolver.setCharacterEncoding("UTF-8");
        SpringTemplateEngine engine = new SpringTemplateEngine();
        engine.setTemplateResolver(resolver);
        return engine;
    }

    private static NotificationProperties properties() {
        NotificationProperties properties = new NotificationProperties();
        properties.setLinkBase("https://shop.example/");
        return properties;
    }

    private static String html(MimeMessage mail) throws Exception {
        return MailParts.html(mail);
    }

    private static String text(MimeMessage mail) throws Exception {
        return MailParts.text(mail);
    }
}
