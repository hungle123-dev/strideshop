package com.strideshop.cart.infrastructure.restapi;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.util.Currency;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.annotation.Transactional;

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

@IntegrationTest
@Transactional
class WishlistIT {
    private static final String URI = "/api/v1/me/wishlist";
    @Autowired MockMvcTester mvc;
    @Autowired JwtEncoder encoder;
    @Autowired Clock clock;
    @Autowired JdbcClient jdbc;
    @Autowired CategoryPersistenceAdapter categories;
    @Autowired ProductPersistenceAdapter products;
    @Autowired StockItemPersistenceAdapter stock;
    @Autowired EntityManager em;

    private final UUID an = UUID.randomUUID();
    private final UUID binh = UUID.randomUUID();

    @BeforeEach
    void catalog() {
        Category shoes = categories.save(Category.root("Shoes", 1));
        Product product = Product.draft("Evo", ProductLine.PERFORMANCE, Gender.MEN, shoes.getId());
        for (String code : List.of("EVO1", "EVO2")) {
            Colorway color =
                    product.addColorway(
                            code,
                            code,
                            Set.of("black"),
                            Money.ofMinor(500000, Currency.getInstance("VND")));
            color.addImage("https://cdn.example/" + code + ".webp");
            color.addSku(new Size("42", 420));
        }
        product.publish(Instant.parse("2026-01-01T00:00:00Z"));
        products.save(product);
        for (Colorway color : product.getColorways()) {
            stock.save(StockItem.of(color.getSkus().getFirst().getId(), 1));
        }
        em.flush();
    }

    @Test
    void putMergeDelete_areIdempotent_andScopedToCaller() {
        assertThat(mvc.get().uri(URI)).hasStatus(401);
        for (int i = 0; i < 2; i++) {
            assertThat(as(an, mvc.put().uri(URI + "/EVO1"))).hasStatus(204);
            assertThat(merge(an)).hasStatus(204);
        }
        assertThat(as(binh, mvc.get().uri(URI)))
                .bodyJson()
                .extractingPath("$.data.colorwayCodes")
                .asArray()
                .isEmpty();
        assertThat(as(binh, mvc.delete().uri(URI + "/EVO1"))).hasStatus(204);
        assertThat(as(an, mvc.get().uri(URI)))
                .bodyJson()
                .extractingPath("$.data.colorwayCodes")
                .asArray()
                .containsExactlyInAnyOrder("EVO1", "EVO2");
        for (int i = 0; i < 2; i++)
            assertThat(as(an, mvc.delete().uri(URI + "/EVO1"))).hasStatus(204);
        assertThat(as(an, mvc.get().uri(URI)))
                .bodyJson()
                .extractingPath("$.data.colorwayCodes")
                .asArray()
                .containsExactly("EVO2");
    }

    @Test
    void withdrawnCodes_surviveMerge_butOnlyPublicCardsCanBeOpened() {
        assertThat(as(an, mvc.put().uri(URI + "/EVO1"))).hasStatus(204);
        jdbc.sql("UPDATE catalog.colorway SET hidden=true WHERE code='EVO1'").update();
        assertThat(mvc.get().uri("/api/v1/products/cards?code=EVO1,EVO2,NOPE"))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.data[*].colorwayCode")
                .asArray()
                .containsExactly("EVO2");
        assertThat(as(an, mvc.get().uri(URI)))
                .bodyJson()
                .extractingPath("$.data.colorwayCodes")
                .asArray()
                .containsExactly("EVO1");
        assertThat(as(an, mvc.put().uri(URI + "/EVO1"))).hasStatus(204);
        jdbc.sql("UPDATE catalog.product SET status='ARCHIVED' WHERE slug='evo'").update();
        em.clear();
        assertThat(as(binh, mvc.put().uri(URI + "/EVO2"))).hasStatus(404);
        assertThat(merge(binh)).hasStatus(204);
        assertThat(as(binh, mvc.get().uri(URI)))
                .bodyJson()
                .extractingPath("$.data.colorwayCodes")
                .asArray()
                .containsExactlyInAnyOrder("EVO1", "EVO2");
        assertThat(mvc.get().uri("/api/v1/products/cards?code=EVO1,EVO2"))
                .bodyJson()
                .extractingPath("$.data")
                .asArray()
                .isEmpty();
        assertThat(as(an, mvc.delete().uri(URI + "/EVO1"))).hasStatus(204);
    }

    @Test
    void invalidCodes_areRejected() {
        assertThat(as(an, mvc.put().uri(URI + "/bad"))).hasStatus(400);
        assertThat(
                        as(
                                an,
                                mvc.post()
                                        .uri(URI + "/merge")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content("{\"colorwayCodes\":[null]}")))
                .hasStatus(400);
        assertThat(mvc.get().uri("/api/v1/products/cards?code=bad")).hasStatus(400);
    }

    private MvcTestResult merge(UUID owner) {
        return as(
                owner,
                mvc.post()
                        .uri(URI + "/merge")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"colorwayCodes\":[\"EVO1\",\"EVO2\",\"EVO2\",\"NOPE\"]}"));
    }

    private MvcTestResult as(UUID account, MockMvcTester.MockMvcRequestBuilder request) {
        Instant now = Instant.now(clock);
        String token =
                encoder.encode(
                                JwtEncoderParameters.from(
                                        JwtClaimsSet.builder()
                                                .issuer("strideshop")
                                                .subject(account.toString())
                                                .claim("roles", List.of("CUSTOMER"))
                                                .issuedAt(now)
                                                .expiresAt(now.plusSeconds(900))
                                                .build()))
                        .getTokenValue();
        return request.header("Authorization", "Bearer " + token).exchange();
    }
}
