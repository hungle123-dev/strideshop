package com.strideshop.ordering.infrastructure.restapi;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Currency;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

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
import com.strideshop.ordering.application.dto.PlaceOrderCommand;
import com.strideshop.ordering.application.port.driving.PlaceOrderUseCase;
import com.strideshop.ordering.domain.model.PaymentMethod;
import com.strideshop.ordering.domain.model.ShippingAddress;
import com.strideshop.ordering.domain.model.ShippingMethod;
import com.strideshop.support.AsyncTasks;
import com.strideshop.support.IntegrationTest;

/**
 * ORD-13 acceptance (FR-ORD-05, BD-15, M6 plan D-8): the right number and email show the order with
 * the phone and address hidden; anything wrong gets one and the same answer; account orders follow
 * the same rule; no sign-in needed.
 */
@IntegrationTest
class OrderLookupIT {

    private static final String LOOKUP = "/api/v1/orders/lookup";
    private static final Currency VND = Currency.getInstance("VND");

    @Autowired MockMvcTester mvc;
    @Autowired CategoryPersistenceAdapter categories;
    @Autowired ProductPersistenceAdapter products;
    @Autowired StockItemPersistenceAdapter stockItems;
    @Autowired AddCartItemUseCase addToCart;
    @Autowired PlaceOrderUseCase placeOrder;
    @Autowired AsyncTasks async;
    @Autowired JdbcClient jdbc;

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
    }

    @AfterEach
    void cleanUp() {
        async.awaitIdle();
        for (String table :
                new String[] {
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
    void rightNumberAndEmail_showTheOrder_phoneAddressAndEmailHidden() throws Exception {
        String number = place(null);

        MvcTestResult found = lookUp(number.toLowerCase(), "  Lan@Example.com ");

        assertThat(found).hasStatusOk();
        assertThat(found.getResponse().getHeader("Cache-Control")).isEqualTo("no-store");
        var json = assertThat(found).bodyJson();
        json.extractingPath("$.data.orderNumber").isEqualTo(number);
        json.extractingPath("$.data.status").isEqualTo("CONFIRMED_COD");
        json.extractingPath("$.data.lines[0].productName").isEqualTo("Evo Runner");
        json.extractingPath("$.data.total.amount").isEqualTo(930_000);
        json.extractingPath("$.data.email").isEqualTo("l***@example.com");
        json.extractingPath("$.data.shippingAddress.fullName").isEqualTo("T. T. Lan");
        json.extractingPath("$.data.shippingAddress.phone").isEqualTo("09******67");
        json.extractingPath("$.data.shippingAddress.line1").isEqualTo("");
        json.extractingPath("$.data.shippingAddress.ward").isEqualTo("");
        json.extractingPath("$.data.shippingAddress.district").isEqualTo("Hoan Kiem");
        json.extractingPath("$.data.shippingAddress.province").isEqualTo("Ha Noi");
        assertThat(found.getResponse().getContentAsString())
                .doesNotContain("0901234567")
                .doesNotContain("1 Duong ABC")
                .doesNotContain("lan@example.com");
    }

    @Test
    void accountOrder_followsTheSameRule() {
        String number = place(UUID.randomUUID());

        assertThat(lookUp(number, "lan@example.com")).hasStatusOk();
        assertThat(lookUp(number, "other@example.com")).hasStatus(HttpStatus.NOT_FOUND);
    }

    /** D-8: wrong email, unknown number, malformed either: one answer, nothing to tell apart. */
    @Test
    void anythingWrong_getsTheSameAnswer() {
        String number = place(null);

        String wrongEmail = body(lookUp(number, "other@example.com"));
        String unknownNumber = body(lookUp("SS-2026-999999", "lan@example.com"));
        String notAnEmail = body(lookUp(number, "lan"));
        String notANumber = body(lookUp("hello", "lan@example.com"));

        assertThat(wrongEmail).contains("ORDER_NOT_FOUND");
        assertThat(sameExceptTheNumber(unknownNumber, "SS-2026-999999", number))
                .isEqualTo(wrongEmail);
        assertThat(notAnEmail).isEqualTo(wrongEmail);
        assertThat(sameExceptTheNumber(notANumber, "hello", number)).isEqualTo(wrongEmail);
    }

    @Test
    void blankFields_areABadRequest() {
        assertThat(lookUp("", "")).hasStatus(HttpStatus.BAD_REQUEST);
    }

    private MvcTestResult lookUp(String number, String email) {
        return mvc.post()
                .uri(LOOKUP)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"orderNumber\":\"%s\",\"email\":\"%s\"}".formatted(number, email))
                .exchange();
    }

    private static String body(MvcTestResult result) {
        assertThat(result).hasStatus(HttpStatus.NOT_FOUND);
        try {
            return withoutRequestId(result.getResponse().getContentAsString());
        } catch (java.io.UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The answer echoes the number the caller typed; nothing else may differ. */
    private static String sameExceptTheNumber(String body, String typed, String number) {
        return body.replace(typed, number);
    }

    /** Every answer carries its own request id. */
    private static String withoutRequestId(String body) {
        return body.replaceAll("\"requestId\":\"[^\"]*\"", "");
    }

    private String place(UUID account) {
        async.awaitIdle();
        CartOwner owner = account == null ? CartOwner.guest(null) : CartOwner.customer(account);
        UUID cart = addToCart.execute(new AddCartItemCommand(owner, sku, 1)).id();
        long version =
                jdbc.sql("SELECT version FROM cart.cart WHERE id = ?")
                        .param(cart)
                        .query(Long.class)
                        .single();
        return placeOrder
                .place(
                        new PlaceOrderCommand(
                                account,
                                cart,
                                new Email("lan@example.com"),
                                new ShippingAddress(
                                        "Tran Thi Lan",
                                        "0901234567",
                                        "1 Duong ABC",
                                        null,
                                        "Hang Bac",
                                        "Hoan Kiem",
                                        "Ha Noi"),
                                ShippingMethod.STANDARD,
                                PaymentMethod.COD,
                                Money.ofMinor(account == null ? 930_000 : 900_000, VND),
                                version))
                .orderNumber();
    }
}
