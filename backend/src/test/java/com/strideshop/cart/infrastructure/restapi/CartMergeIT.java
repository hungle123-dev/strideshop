package com.strideshop.cart.infrastructure.restapi;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Currency;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.jayway.jsonpath.JsonPath;
import com.strideshop.catalog.domain.model.Category;
import com.strideshop.catalog.domain.model.Colorway;
import com.strideshop.catalog.domain.model.Gender;
import com.strideshop.catalog.domain.model.Product;
import com.strideshop.catalog.domain.model.ProductLine;
import com.strideshop.catalog.domain.model.Size;
import com.strideshop.catalog.infrastructure.adapter.CategoryPersistenceAdapter;
import com.strideshop.catalog.infrastructure.adapter.ProductPersistenceAdapter;
import com.strideshop.common.domain.model.Money;
import com.strideshop.inventory.domain.model.StockItem;
import com.strideshop.inventory.infrastructure.adapter.StockItemPersistenceAdapter;
import com.strideshop.support.IntegrationTest;

/**
 * CART-05 acceptance (FR-CART-04, M4 plan D-6, D-7): the cart follows the account, merging twice
 * never adds twice, and an old cookie opens nothing. Not {@code @Transactional}: every request
 * commits on its own, as in production.
 */
@IntegrationTest
class CartMergeIT {

    private static final Currency VND = Currency.getInstance("VND");

    @Autowired MockMvcTester mvc;
    @Autowired JwtEncoder encoder;
    @Autowired CategoryPersistenceAdapter categories;
    @Autowired ProductPersistenceAdapter products;
    @Autowired StockItemPersistenceAdapter stockItems;
    @Autowired JdbcClient jdbc;

    /** Account id; {@link #token} turns it into an access token. */
    private final String lan = UUID.randomUUID().toString();

    private UUID size42;
    private UUID size43;

    @BeforeEach
    void catalog() {
        Category shoes = categories.save(Category.root("Shoes", 1));
        Product evo =
                Product.draft("Evo Runner", ProductLine.PERFORMANCE, Gender.MEN, shoes.getId());
        Colorway black =
                evo.addColorway(
                        "EVO1", "Midnight Black", Set.of("black"), Money.ofMinor(900_000, VND));
        black.addImage("https://cdn.example/EVO1/1.webp");
        size42 = black.addSku(new Size("42", 420)).getId();
        size43 = black.addSku(new Size("43", 430)).getId();
        evo.publish(Instant.parse("2026-01-01T00:00:00Z"));
        products.save(evo);
        stockItems.save(StockItem.of(size42, 100));
        stockItems.save(StockItem.of(size43, 100));
    }

    @AfterEach
    void cleanUp() {
        for (String table :
                new String[] {
                    "inventory.stock_item", "cart.cart", "catalog.product", "catalog.category"
                }) {
            jdbc.sql("DELETE FROM " + table).update();
        }
    }

    @Test
    void firstSignIn_theGuestCartBecomesTheirs_withTheSameId() {
        Cookie cookie = guestCart(size42, 2);

        MvcTestResult merged = merge(lan, cookie);

        assertThat(merged).hasStatusOk();
        assertThat(merged).bodyJson().extractingPath("$.data.cart.totalQuantity").isEqualTo(2);
        assertThat(merged).bodyJson().extractingPath("$.data.cappedSkuIds").asArray().isEmpty();
        assertThat(merged.getResponse().getCookie("cart_id").getMaxAge()).isZero(); // deleted
        // same id: a card order still waiting for payment keeps recognising its cart (BD-09)
        assertThat(
                        jdbc.sql("SELECT id FROM cart.cart WHERE customer_id = ?")
                                .param(UUID.fromString(lan))
                                .query(UUID.class)
                                .single())
                .isEqualTo(UUID.fromString(cookie.getValue()));
        assertThat(count(lan, null)).isEqualTo(2); // any other device, no cookie
    }

    @Test
    void bothCartsHaveItems_areAddedUp_cappedAtFive_andTheGuestCartIsGone() {
        add(lan, null, size42, 3);
        Cookie cookie = guestCart(size42, 4);
        add(null, cookie, size43, 1);

        MvcTestResult merged = merge(lan, cookie);

        var json = assertThat(merged).bodyJson();
        json.extractingPath("$.data.cart.lines[*].quantity").asArray().containsExactly(5, 1);
        json.extractingPath("$.data.cappedSkuIds").asArray().containsExactly(size42.toString());
        assertThat(carts()).isOne();
    }

    @Test
    void mergingAgain_addsNothing() {
        add(lan, null, size42, 1);
        Cookie cookie = guestCart(size42, 2);

        merge(lan, cookie);
        MvcTestResult again = merge(lan, cookie); // the first answer was lost on the way

        assertThat(again).hasStatusOk();
        assertThat(again).bodyJson().extractingPath("$.data.cart.totalQuantity").isEqualTo(3);
    }

    @Test
    void nothingToMerge_isTheAccountsCart() {
        assertThat(merge(lan, null)).hasStatusOk();
        assertThat(merge(lan, new Cookie("cart_id", "garbage"))).hasStatusOk();
        assertThat(merge(lan, new Cookie("cart_id", UUID.randomUUID().toString()))).hasStatusOk();
        assertThat(carts()).isZero(); // no empty cart is left behind (BD-07)
    }

    @Test
    void merge_needsAnAccount() {
        Cookie cookie = guestCart(size42, 2);

        assertThat(merge(null, cookie)).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(count(null, cookie)).isEqualTo(2);
    }

    @RepeatedTest(5)
    void sameMergeEightTimesAtOnce_addsOnce() throws Exception {
        add(lan, null, size42, 1);
        Cookie cookie = guestCart(size42, 2);

        List<MvcTestResult> results = atOnce(Collections.nCopies(8, () -> merge(lan, cookie)));

        assertThat(results).allSatisfy(r -> assertThat(r).hasStatusOk());
        assertThat(count(lan, null)).isEqualTo(3);
        assertThat(carts()).isOne();
    }

    /** Nobody has a cart yet, so every device tries to make its own cart the account's one. */
    @RepeatedTest(5)
    void firstSignInOnFourDevicesAtOnce_keepsEveryItem_inOneCart() throws Exception {
        List<Callable<MvcTestResult>> devices = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            Cookie cookie = guestCart(size42, 1);
            devices.add(() -> merge(lan, cookie));
        }

        List<MvcTestResult> results = atOnce(devices);

        assertThat(results).allSatisfy(r -> assertThat(r).hasStatusOk());
        assertThat(count(lan, null)).isEqualTo(4);
        assertThat(carts()).isOne();
    }

    /**
     * Another tab, not signed in yet, adds a pair while the cart moves into the account. Caught a
     * deadlock: the two used to lock the cart and its lines in opposite order.
     */
    @RepeatedTest(20)
    void addingWhileMerging_neverLosesWhatWasAccepted() throws Exception {
        add(lan, null, size42, 1);
        Cookie cookie = guestCart(size43, 1);

        List<MvcTestResult> results =
                atOnce(List.of(() -> merge(lan, cookie), () -> add(null, cookie, size43, 1)));

        assertThat(results.get(0)).hasStatusOk();
        int added = results.get(1).getResponse().getStatus();
        assertThat(added).isIn(200, 409); // 409: told to try again, nothing was added
        assertThat(
                        jdbc.sql("SELECT sum(quantity) FROM cart.cart_line")
                                .query(Integer.class)
                                .single())
                .isEqualTo(added == 200 ? 3 : 2);
    }

    @Test
    void afterSigningOut_theOldCookieOpensNothing_notEvenForAnotherAccount() {
        Cookie cookie = guestCart(size42, 2);
        merge(lan, cookie);
        String binh = UUID.randomUUID().toString();

        assertThat(count(null, cookie)).isZero();
        assertThat(merge(binh, cookie)).hasStatusOk();
        assertThat(count(binh, cookie)).isZero();
        assertThat(quote(null, cookie)).hasStatus(HttpStatus.CONFLICT); // CART_EMPTY
        assertThat(mvc.delete().uri("/api/v1/cart/items/" + size42).cookie(cookie))
                .hasStatus(HttpStatus.NOT_FOUND);
        // adding starts a new cart instead of touching Lan's
        MvcTestResult next = add(null, cookie, size43, 1);
        assertThat(next.getResponse().getCookie("cart_id").getValue())
                .isNotEqualTo(cookie.getValue());
        assertThat(count(lan, null)).isEqualTo(2);
    }

    @Test
    void signedIn_theAccountsCartIsUsed_whateverTheCookieSays() {
        Cookie cookie = guestCart(size43, 5);

        MvcTestResult added = add(lan, cookie, size42, 1);

        assertThat(added).bodyJson().extractingPath("$.data.totalQuantity").isEqualTo(1);
        assertThat(added.getResponse().getCookie("cart_id")).isNull();
        assertThat(quote(lan, cookie))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.data.lines[*].skuId")
                .asArray()
                .containsExactly(size42.toString());
        assertThat(count(null, cookie)).isEqualTo(5); // untouched until merged
    }

    // ---- helpers ----

    private Cookie guestCart(UUID skuId, int quantity) {
        return add(null, null, skuId, quantity).getResponse().getCookie("cart_id");
    }

    private MvcTestResult add(String account, Cookie cookie, UUID skuId, int quantity) {
        return send(
                mvc.post()
                        .uri("/api/v1/cart/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"skuId\":\"" + skuId + "\",\"quantity\":" + quantity + "}"),
                account,
                cookie);
    }

    private MvcTestResult merge(String account, Cookie cookie) {
        return send(mvc.post().uri("/api/v1/cart/merge"), account, cookie);
    }

    private MvcTestResult quote(String account, Cookie cookie) {
        return send(
                mvc.post()
                        .uri("/api/v1/checkout/quote")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"shippingMethod\":\"STANDARD\"}"),
                account,
                cookie);
    }

    private int count(String account, Cookie cookie) {
        MvcTestResult result = send(mvc.get().uri("/api/v1/cart/count"), account, cookie);
        return JsonPath.read(
                new String(result.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8),
                "$.data.count");
    }

    private MvcTestResult send(
            MockMvcTester.MockMvcRequestBuilder request, String account, Cookie cookie) {
        if (account != null) {
            request.header("Authorization", "Bearer " + token(account));
        }
        if (cookie != null) {
            request.cookie(cookie);
        }
        return request.exchange();
    }

    private String token(String accountId) {
        Instant now = Instant.now();
        return encoder.encode(
                        JwtEncoderParameters.from(
                                JwtClaimsSet.builder()
                                        .issuer("strideshop")
                                        .subject(accountId)
                                        .claim("roles", List.of("CUSTOMER"))
                                        .issuedAt(now)
                                        .expiresAt(now.plusSeconds(900))
                                        .build()))
                .getTokenValue();
    }

    private int carts() {
        return jdbc.sql("SELECT count(*) FROM cart.cart").query(Integer.class).single();
    }

    /** Every request starts at the same instant on a virtual thread. */
    private static List<MvcTestResult> atOnce(List<Callable<MvcTestResult>> requests)
            throws Exception {
        CountDownLatch go = new CountDownLatch(1);
        List<Future<MvcTestResult>> futures = new ArrayList<>();
        try (ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor()) {
            for (Callable<MvcTestResult> request : requests) {
                futures.add(
                        pool.submit(
                                () -> {
                                    go.await();
                                    return request.call();
                                }));
            }
            go.countDown();
        }
        List<MvcTestResult> results = new ArrayList<>();
        for (Future<MvcTestResult> future : futures) {
            results.add(future.get());
        }
        return results;
    }
}
