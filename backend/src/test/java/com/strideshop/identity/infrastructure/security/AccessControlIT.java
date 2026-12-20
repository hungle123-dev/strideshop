package com.strideshop.identity.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import com.jayway.jsonpath.JsonPath;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.strideshop.support.IntegrationTest;

/** AUTH-02, docs/08 §2: who may call what, checked against every endpoint the app really has. */
@IntegrationTest
class AccessControlIT {

    private static final Set<String> EVERYBODY = Set.of("ANONYMOUS", "CUSTOMER", "STAFF", "ADMIN");
    private static final Set<String> SIGNED_IN = Set.of("CUSTOMER", "STAFF", "ADMIN");
    private static final Set<String> STAFF = Set.of("STAFF", "ADMIN");
    private static final Set<String> ADMIN = Set.of("ADMIN");

    /**
     * The access table. A new endpoint fails {@link #tableCoversEveryEndpoint} until it is here.
     */
    private static final Map<String, Set<String>> MAY_CALL =
            new TreeMap<>(
                    Map.ofEntries(
                            Map.entry("GET /api/v1/categories/tree", EVERYBODY),
                            Map.entry("GET /api/v1/products", EVERYBODY),
                            Map.entry("GET /api/v1/products/facets", EVERYBODY),
                            Map.entry("GET /api/v1/products/cards", EVERYBODY),
                            Map.entry("GET /api/v1/me/wishlist", SIGNED_IN),
                            Map.entry("PUT /api/v1/me/wishlist/{colorwayCode}", SIGNED_IN),
                            Map.entry("DELETE /api/v1/me/wishlist/{colorwayCode}", SIGNED_IN),
                            Map.entry("POST /api/v1/me/wishlist/merge", SIGNED_IN),
                            Map.entry("GET /api/v1/search/suggestions", EVERYBODY),
                            Map.entry("GET /api/v1/products/{colorwayCode}", EVERYBODY),
                            Map.entry("GET /api/v1/cart", EVERYBODY),
                            Map.entry("GET /api/v1/cart/count", EVERYBODY),
                            Map.entry("POST /api/v1/cart/items", EVERYBODY),
                            Map.entry("PATCH /api/v1/cart/items/{skuId}", EVERYBODY),
                            Map.entry("DELETE /api/v1/cart/items/{skuId}", EVERYBODY),
                            Map.entry("POST /api/v1/cart/merge", SIGNED_IN),
                            Map.entry("POST /api/v1/checkout/quote", EVERYBODY),
                            Map.entry("POST /api/v1/checkout/orders", EVERYBODY),
                            Map.entry("GET /api/v1/checkout/orders/{orderNumber}", EVERYBODY),
                            Map.entry(
                                    "POST /api/v1/checkout/orders/{orderNumber}/payment",
                                    EVERYBODY),
                            // REV-07: whoever may see the order may abandon it while unpaid
                            Map.entry(
                                    "POST /api/v1/checkout/orders/{orderNumber}/cancel", EVERYBODY),
                            Map.entry("GET /api/v1/checkout/shipping-policy", EVERYBODY),
                            Map.entry("GET /api/v1/orders", SIGNED_IN),
                            // ORD-13: number + email, masked, view only
                            Map.entry("POST /api/v1/orders/lookup", EVERYBODY),
                            Map.entry("GET /api/v1/orders/{orderNumber}", SIGNED_IN),
                            Map.entry("POST /api/v1/orders/{orderNumber}/cancel", SIGNED_IN),
                            Map.entry("GET /api/v1/admin/orders", STAFF),
                            Map.entry("GET /api/v1/admin/orders/{orderNumber}", STAFF),
                            Map.entry("POST /api/v1/admin/orders/{orderNumber}/transitions", STAFF),
                            Map.entry("GET /api/v1/admin/categories", ADMIN),
                            Map.entry("POST /api/v1/admin/categories", ADMIN),
                            Map.entry("PUT /api/v1/admin/categories/{categoryId}", ADMIN),
                            Map.entry("GET /api/v1/admin/products", ADMIN),
                            Map.entry("POST /api/v1/admin/products", ADMIN),
                            Map.entry("GET /api/v1/admin/products/{productId}", ADMIN),
                            Map.entry("PUT /api/v1/admin/products/{productId}", ADMIN),
                            Map.entry("GET /api/v1/admin/products/{productId}/last-edit", ADMIN),
                            Map.entry("GET /api/v1/admin/products/{productId}/stock", ADMIN),
                            Map.entry("POST /api/v1/admin/products/{productId}/publish", ADMIN),
                            Map.entry("POST /api/v1/admin/products/{productId}/archive", ADMIN),
                            Map.entry("POST /api/v1/admin/products/{productId}/colorways", ADMIN),
                            Map.entry("PUT /api/v1/admin/colorways/{colorwayId}", ADMIN),
                            Map.entry("POST /api/v1/admin/colorways/{colorwayId}/skus", ADMIN),
                            Map.entry("PUT /api/v1/admin/skus/{skuId}", ADMIN),
                            Map.entry("POST /api/v1/admin/skus/{skuId}/stock-adjustments", ADMIN),
                            Map.entry("POST /api/v1/admin/media/presigned-upload", ADMIN),
                            Map.entry("PUT /api/v1/admin/colorways/{colorwayId}/images", ADMIN),
                            Map.entry("POST /api/v1/webhooks/stripe", EVERYBODY),
                            Map.entry("POST /api/v1/auth/register", EVERYBODY),
                            Map.entry("POST /api/v1/auth/login", EVERYBODY),
                            Map.entry("POST /api/v1/auth/refresh", EVERYBODY),
                            Map.entry("POST /api/v1/auth/logout", EVERYBODY),
                            Map.entry("POST /api/v1/auth/password/forgot", EVERYBODY),
                            Map.entry("POST /api/v1/auth/password/reset", EVERYBODY),
                            Map.entry("GET /api/v1/me", SIGNED_IN),
                            Map.entry("GET /api/v1/me/addresses", SIGNED_IN),
                            Map.entry("POST /api/v1/me/addresses", SIGNED_IN),
                            Map.entry("PUT /api/v1/me/addresses/{addressId}", SIGNED_IN),
                            Map.entry("DELETE /api/v1/me/addresses/{addressId}", SIGNED_IN)));

    @Autowired MockMvcTester mvc;
    @Autowired JwtEncoder encoder;
    @Autowired JdbcClient jdbc;

    @Autowired
    @Qualifier("requestMappingHandlerMapping") RequestMappingHandlerMapping endpoints;

    @AfterEach
    void cleanUp() {
        jdbc.sql("DELETE FROM common.idempotency_key").update();
    }

    @Test
    void tableCoversEveryEndpoint() {
        Set<String> actual = new TreeSet<>();
        endpoints
                .getHandlerMethods()
                .forEach(
                        (info, handler) -> {
                            if (!handler.getBeanType().getName().startsWith("com.strideshop.")) {
                                return;
                            }
                            info.getMethodsCondition()
                                    .getMethods()
                                    .forEach(
                                            method ->
                                                    info.getPatternValues()
                                                            .forEach(
                                                                    p ->
                                                                            actual.add(
                                                                                    method + " "
                                                                                            + p)));
                        });

        assertThat(MAY_CALL.keySet()).isEqualTo(actual);
    }

    @Test
    void everyEndpoint_letsInExactlyTheRolesInTheTable() {
        MAY_CALL.forEach(
                (endpoint, allowed) -> {
                    for (String role : EVERYBODY) {
                        String code = gateAnswer(endpoint, role);
                        String expected =
                                allowed.contains(role)
                                        ? "let in"
                                        : role.equals("ANONYMOUS")
                                                ? "UNAUTHENTICATED"
                                                : "FORBIDDEN";
                        assertThat(code).as(endpoint + " as " + role).isEqualTo(expected);
                    }
                });
    }

    /** Admin URLs without an endpoint yet (M5) are closed too, staff kept out of the admin's. */
    @ParameterizedTest
    @CsvSource({
        "/api/v1/admin/orders/SS-2026-000001, ANONYMOUS, 401",
        "/api/v1/admin/orders/SS-2026-000001, CUSTOMER, 403",
        "/api/v1/admin/orders/SS-2026-000001, ADMIN, 404",
        "/api/v1/admin/products, ANONYMOUS, 401",
        "/api/v1/admin/products, CUSTOMER, 403",
        "/api/v1/admin/products, STAFF, 403",
        "/api/v1/admin/products, ADMIN, 200",
        "/api/v1/admin/promotions, STAFF, 403",
        "/api/v1/admin/promotions, ADMIN, 404",
        "/api/v1/forgotten-in-the-table, ANONYMOUS, 401"
    })
    void adminUrls(String url, String role, int status) {
        assertThat(call(HttpMethod.GET, url, role)).hasStatus(status);
    }

    @Test
    void headOfTheShopsPages_isPublicLikeGet() {
        assertThat(call(HttpMethod.HEAD, "/api/v1/products", "ANONYMOUS")).hasStatusOk();
        assertThat(call(HttpMethod.HEAD, "/api/v1/categories/tree", "ANONYMOUS")).hasStatusOk();
        assertThat(call(HttpMethod.HEAD, "/api/v1/me", "ANONYMOUS"))
                .hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void nothingIsCached_unlessTheEndpointSaysSo() {
        assertThat(cacheControl("/api/v1/products")).contains("no-store");
        assertThat(cacheControl("/api/v1/categories/tree"))
                .contains("max-age")
                .doesNotContain("no-store");
    }

    private String cacheControl(String url) {
        return call(HttpMethod.GET, url, "ANONYMOUS").getResponse().getHeader("Cache-Control");
    }

    @Test
    void refusals_areProblemJson() {
        MvcTestResult unauthenticated = call(HttpMethod.GET, "/api/v1/me", "ANONYMOUS");
        MvcTestResult forbidden = call(HttpMethod.GET, "/api/v1/admin/products", "CUSTOMER");

        assertThat(unauthenticated).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(unauthenticated).headers().hasValue("WWW-Authenticate", "Bearer");
        assertThat(unauthenticated).bodyJson().extractingPath("$.requestId").isNotNull();
        assertThat(unauthenticated).bodyJson().extractingPath("$.instance").isEqualTo("/api/v1/me");
        assertThat(forbidden).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(forbidden).bodyJson().extractingPath("$.code").isEqualTo("FORBIDDEN");
    }

    @Test
    void forgedTokens_areRefused() {
        String good = token("CUSTOMER", "strideshop", 900);
        String[] parts = good.split("\\.");
        String adminPayload = base64(decode(parts[1]).replace("[\"CUSTOMER\"]", "[\"ADMIN\"]"));
        assertThat(decode(adminPayload)).contains("ADMIN");
        JwtEncoder stranger =
                new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(JwtKeys.generate())));

        Map<String, String> forged =
                Map.of(
                        "role changed, old signature",
                        parts[0] + "." + adminPayload + "." + parts[2],
                        "alg none, no signature",
                        base64("{\"alg\":\"none\"}") + "." + adminPayload + ".",
                        "signed with another key",
                        sign(stranger, "ADMIN", "strideshop", 900),
                        "from another issuer",
                        token("ADMIN", "somebody-else", 900),
                        "expired a minute ago",
                        token("ADMIN", "strideshop", -60),
                        "not a token",
                        "abc");

        forged.forEach(
                (name, token) ->
                        assertThat(callWith(HttpMethod.GET, "/api/v1/admin/products", token))
                                .as(name)
                                .hasStatus(HttpStatus.UNAUTHORIZED));
        assertThat(callWith(HttpMethod.GET, "/api/v1/admin/products", good))
                .hasStatus(HttpStatus.FORBIDDEN); // the untouched one is a real customer
    }

    @Test
    void expiredToken_isNoticedOnPublicUrls_butNotWhereTokensAreRenewed() {
        String expired = token("CUSTOMER", "strideshop", -60);

        assertThat(callWith(HttpMethod.GET, "/api/v1/cart", expired))
                .hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(callWith(HttpMethod.POST, "/api/v1/auth/logout", expired))
                .hasStatus(HttpStatus.NO_CONTENT);
    }

    /** The gate stands before the idempotency filter: a 401 must not be remembered for the key. */
    @Test
    void orderRefusedForAnExpiredToken_canBeSentAgainWithTheSameKey() {
        String key = UUID.randomUUID().toString();

        MvcTestResult refused = order(key, token("CUSTOMER", "strideshop", -60));
        MvcTestResult again = order(key, token("CUSTOMER", "strideshop", 900));

        assertThat(refused).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(again).hasStatus(HttpStatus.CONFLICT);
        assertThat(again).bodyJson().extractingPath("$.code").isEqualTo("CART_EMPTY");
        assertThat(again.getResponse().getHeader("Idempotent-Replayed")).isNull();
    }

    private MvcTestResult order(String key, String token) {
        return mvc.post()
                .uri("/api/v1/checkout/orders")
                .header("Authorization", "Bearer " + token)
                .header("Idempotency-Key", key)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                        """
                        {"email": "guest@example.com",
                         "shippingAddress": {"fullName": "Nguyen Van A", "phone": "0900000000",
                                             "line1": "1 Duong ABC", "ward": "Phuong 1", "province": "Ha Noi"},
                         "shippingMethod": "STANDARD", "paymentMethod": "COD",
                         "expectedTotal": {"amount": 0, "currency": "VND"},
                         "expectedCartVersion": 0}
                        """)
                .exchange();
    }

    /**
     * "let in", or the code the gate refused with; what the controller says then does not matter.
     */
    private String gateAnswer(String endpoint, String role) {
        String[] parts = endpoint.split(" ");
        String url =
                parts[1].replace("{skuId}", UUID.randomUUID().toString())
                        .replace("{orderNumber}", "SS-2026-000001")
                        .replace("{colorwayCode}", "NOPE99")
                        .replace("{categoryId}", UUID.randomUUID().toString())
                        .replace("{productId}", UUID.randomUUID().toString())
                        .replace("{colorwayId}", UUID.randomUUID().toString())
                        .replace("{addressId}", UUID.randomUUID().toString());
        MvcTestResult result = call(HttpMethod.valueOf(parts[0]), url, role);
        int status = result.getResponse().getStatus();
        if (status != 401 && status != 403) {
            return "let in";
        }
        String code =
                JsonPath.read(
                        new String(
                                result.getResponse().getContentAsByteArray(),
                                StandardCharsets.UTF_8),
                        "$.code");
        // a role without an account row: /me lets it in, then finds nobody
        boolean byTheGate =
                code.equals("FORBIDDEN")
                        || result.getResponse().getHeader("WWW-Authenticate") != null;
        return byTheGate ? code : "let in";
    }

    private MvcTestResult call(HttpMethod method, String url, String role) {
        return callWith(
                method, url, role.equals("ANONYMOUS") ? null : token(role, "strideshop", 900));
    }

    private MvcTestResult callWith(HttpMethod method, String url, String token) {
        var request =
                mvc.method(method).uri(url).contentType(MediaType.APPLICATION_JSON).content("{}");
        return (token == null ? request : request.header("Authorization", "Bearer " + token))
                .exchange();
    }

    private String token(String role, String issuer, int expiresInSeconds) {
        return sign(encoder, role, issuer, expiresInSeconds);
    }

    private static String sign(JwtEncoder with, String role, String issuer, int expiresInSeconds) {
        Instant expiry = Instant.now().plusSeconds(expiresInSeconds);
        return with.encode(
                        JwtEncoderParameters.from(
                                JwtClaimsSet.builder()
                                        .issuer(issuer)
                                        .subject(UUID.randomUUID().toString())
                                        .claim("roles", List.of(role))
                                        .issuedAt(expiry.minusSeconds(900))
                                        .expiresAt(expiry)
                                        .build()))
                .getTokenValue();
    }

    private static String base64(String text) {
        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(text.getBytes(StandardCharsets.UTF_8));
    }

    private static String decode(String part) {
        return new String(Base64.getUrlDecoder().decode(part), StandardCharsets.UTF_8);
    }
}
