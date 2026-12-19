package com.strideshop.notification.infrastructure.event;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Currency;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.strideshop.cart.application.dto.AddCartItemCommand;
import com.strideshop.cart.application.dto.CartOwner;
import com.strideshop.cart.application.port.driving.AddCartItemUseCase;
import com.strideshop.catalog.domain.model.Category;
import com.strideshop.catalog.domain.model.Colorway;
import com.strideshop.catalog.domain.model.Gender;
import com.strideshop.catalog.domain.model.Product;
import com.strideshop.catalog.domain.model.ProductLine;
import com.strideshop.catalog.domain.model.Size;
import com.strideshop.catalog.infrastructure.adapter.CategoryPersistenceAdapter;
import com.strideshop.catalog.infrastructure.adapter.ProductPersistenceAdapter;
import com.strideshop.common.domain.model.Email;
import com.strideshop.common.domain.model.Money;
import com.strideshop.inventory.domain.model.StockItem;
import com.strideshop.inventory.infrastructure.adapter.StockItemPersistenceAdapter;
import com.strideshop.notification.infrastructure.adapter.MailParts;
import com.strideshop.ordering.application.dto.OrderViewer;
import com.strideshop.ordering.application.dto.PlaceOrderCommand;
import com.strideshop.ordering.application.dto.StaffTransition;
import com.strideshop.ordering.application.dto.TransitionOrderCommand;
import com.strideshop.ordering.application.port.driving.CancelOrderUseCase;
import com.strideshop.ordering.application.port.driving.PlaceOrderUseCase;
import com.strideshop.ordering.application.port.driving.StartCardPaymentUseCase;
import com.strideshop.ordering.application.port.driving.TransitionOrderUseCase;
import com.strideshop.ordering.domain.model.OrderStatus;
import com.strideshop.ordering.domain.model.PaymentMethod;
import com.strideshop.ordering.domain.model.ShippingAddress;
import com.strideshop.ordering.domain.model.ShippingMethod;
import com.strideshop.payment.application.dto.ProviderEventCommand;
import com.strideshop.payment.application.port.driving.HandleProviderEventUseCase;
import com.strideshop.support.AsyncTasks;
import com.strideshop.support.IntegrationTest;
import com.strideshop.support.SentMails;

/**
 * NOTI-01 acceptance on PostgreSQL and RabbitMQ: every status change a customer cares about sends
 * exactly one email, through the outbox, after the commit. SMTP is {@link SentMails}.
 */
@IntegrationTest
class OrderEmailIT {

    private static final Currency VND = Currency.getInstance("VND");

    @Autowired CategoryPersistenceAdapter categories;
    @Autowired ProductPersistenceAdapter products;
    @Autowired StockItemPersistenceAdapter stockItems;
    @Autowired AddCartItemUseCase addToCart;
    @Autowired PlaceOrderUseCase placeOrder;
    @Autowired StartCardPaymentUseCase startCardPayment;
    @Autowired HandleProviderEventUseCase providerEvents;
    @Autowired TransitionOrderUseCase transitions;
    @Autowired CancelOrderUseCase cancelOrder;
    @Autowired SentMails mails;
    @Autowired AsyncTasks async;
    @Autowired JdbcClient jdbc;

    private final UUID lan = UUID.randomUUID();
    private final UUID staff = UUID.randomUUID();
    private UUID sku;

    @BeforeEach
    void catalog() {
        Category shoes = categories.save(Category.root("Shoes", 1));
        Product evo =
                Product.draft("Evo Runner", ProductLine.PERFORMANCE, Gender.MEN, shoes.getId());
        Colorway black =
                evo.addColorway(
                        "EVO1", "Midnight Black", Set.of("black"), Money.ofMinor(900_000, VND));
        black.addImage("https://cdn.example/EVO1/1.webp");
        sku = black.addSku(new Size("42", 420)).getId();
        evo.publish(Instant.parse("2026-01-01T00:00:00Z"));
        products.save(evo);
        stockItems.save(StockItem.of(sku, 100));
        async.awaitIdle();
        mails.clear();
    }

    @AfterEach
    void cleanUp() {
        async.awaitIdle();
        for (String table :
                new String[] {
                    "payment.processed_provider_event",
                    "payment.payment",
                    "common.idempotency_key",
                    "ordering.orders",
                    "inventory.reservation",
                    "inventory.inventory_movement",
                    "inventory.stock_item",
                    "cart.cart",
                    "catalog.product",
                    "catalog.category"
                }) {
            jdbc.sql("DELETE FROM " + table).update();
        }
    }

    @Test
    void codOrder_confirmed_shipped_delivered_oneEmailEach() throws Exception {
        String number = place(lan, PaymentMethod.COD, "Tran Thi Lan");
        assertThat(subjects()).containsExactly("Đã xác nhận đơn hàng " + number);

        advance(number, OrderStatus.CONFIRMED_COD, StaffTransition.PROCESSING, null);
        assertThat(subjects()).hasSize(1); // packing: nothing for the customer to do

        advance(number, OrderStatus.PROCESSING, StaffTransition.SHIPPED, "VN42");
        advance(number, OrderStatus.SHIPPED, StaffTransition.DELIVERED, null);

        assertThat(subjects())
                .containsExactly(
                        "Đã xác nhận đơn hàng " + number,
                        "Đơn hàng " + number + " đã được gửi đi",
                        "Đơn hàng " + number + " đã giao thành công");
        MimeMessage shipped = mails.all().get(1);
        assertThat(SentMails.recipient(shipped)).isEqualTo("lan@example.com");
        assertThat(html(shipped)).contains("VN42").contains("/account/orders/" + number);
    }

    @Test
    void cardOrder_confirmedOnlyOncePaid_cancelSaysTheMoneyComesBack() throws Exception {
        String number = place(lan, PaymentMethod.CARD, "Lan");
        String ref = startCardPayment.start(number, OrderViewer.customer(lan)).providerRef();
        assertThat(subjects()).isEmpty(); // not paid yet: not certain (BD-13)

        providerEvents.handle(
                new ProviderEventCommand(
                        "evt_" + UUID.randomUUID(),
                        "payment_intent.succeeded",
                        ProviderEventCommand.Kind.SUCCEEDED,
                        ref,
                        null));
        cancelOrder.cancel(number, lan);

        assertThat(subjects())
                .containsExactly(
                        "Đã xác nhận đơn hàng " + number, "Đơn hàng " + number + " đã bị hủy");
        assertThat(html(mails.all().getLast())).contains("sẽ được hoàn về thẻ");
    }

    @Test
    void unpaidCardOrderLeft_noEmail() {
        String number = place(lan, PaymentMethod.CARD, "Lan");

        cancelOrder.cancelUnpaid(number, OrderViewer.customer(lan));

        assertThat(subjects()).isEmpty();
    }

    @Test
    void guestOrder_linksToTheLookupPage_nameIsEscaped() throws Exception {
        String number = place(null, PaymentMethod.COD, "<b>Lan</b>");

        String html = html(onlyMail());
        assertThat(html)
                .contains("/orders/lookup?number=" + number)
                .contains("&lt;b&gt;Lan&lt;/b&gt;")
                .doesNotContain("<b>Lan</b>");
    }

    private String place(UUID account, PaymentMethod method, String name) {
        async.awaitIdle();
        CartOwner owner = account == null ? CartOwner.guest(null) : CartOwner.customer(account);
        UUID cart = addToCart.execute(new AddCartItemCommand(owner, sku, 1)).id();
        return placeOrder
                .place(
                        new PlaceOrderCommand(
                                account,
                                cart,
                                new Email("lan@example.com"),
                                new ShippingAddress(
                                        name,
                                        "0900000000",
                                        "1 Duong ABC",
                                        null,
                                        null,
                                        null,
                                        "Ha Noi"),
                                ShippingMethod.STANDARD,
                                method,
                                total(account),
                                version(cart)))
                .orderNumber();
    }

    /** Members ship free (FR-CHK-10); a guest pays the flat fee below the threshold. */
    private static Money total(UUID account) {
        return Money.ofMinor(account == null ? 930_000 : 900_000, VND);
    }

    private long version(UUID cart) {
        return jdbc.sql("SELECT version FROM cart.cart WHERE id = ?")
                .param(cart)
                .query(Long.class)
                .single();
    }

    private void advance(String number, OrderStatus from, StaffTransition to, String tracking) {
        transitions.transition(new TransitionOrderCommand(number, from, to, tracking, null, staff));
    }

    private List<String> subjects() {
        async.awaitIdle();
        return mails.all().stream().map(OrderEmailIT::subject).toList();
    }

    private MimeMessage onlyMail() {
        assertThat(subjects()).hasSize(1);
        return mails.all().getFirst();
    }

    private static String subject(MimeMessage mail) {
        try {
            return mail.getSubject();
        } catch (MessagingException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String html(MimeMessage mail) throws Exception {
        return MailParts.html(mail);
    }
}
