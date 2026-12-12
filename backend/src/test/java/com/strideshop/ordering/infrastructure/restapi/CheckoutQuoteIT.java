package com.strideshop.ordering.infrastructure.restapi;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Currency;
import java.util.Set;
import java.util.UUID;

import jakarta.persistence.EntityManager;
import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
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

/**
 * ORD-02 on PostgreSQL: the cart from CART-01 priced with the catalog's current price and the
 * configured shipping rule (FR-CHK-09, FR-CHK-10; 2.000.000 ₫ free, else 30.000 ₫).
 */
@IntegrationTest
@Transactional
class CheckoutQuoteIT {

    private static final Currency VND = Currency.getInstance("VND");

    @Autowired MockMvcTester mvc;
    @Autowired CategoryPersistenceAdapter categories;
    @Autowired ProductPersistenceAdapter products;
    @Autowired StockItemPersistenceAdapter stockItems;
    @Autowired EntityManager entityManager;

    private UUID size42;

    @BeforeEach
    void catalog() {
        Category shoes =
                categories.save(
                        Category.childOf(categories.save(Category.root("Men", 1)), "Shoes", 1));
        Product evo =
                Product.draft("Evo Runner", ProductLine.PERFORMANCE, Gender.MEN, shoes.getId());
        Colorway black =
                evo.addColorway(
                        "EVO1", "Midnight Black", Set.of("black"), Money.ofMinor(1_200_000, VND));
        black.changePrice(Money.ofMinor(1_200_000, VND), Money.ofMinor(1_000_000, VND));
        black.addImage("https://cdn.example/EVO1/1.webp");
        size42 = black.addSku(new Size("42", 420)).getId();
        evo.publish(Instant.parse("2026-01-01T00:00:00Z"));
        products.save(evo);
        stockItems.save(StockItem.of(size42, 10));
        entityManager.flush();
    }

    @Test
    void belowThreshold_paysFlatShipping_atSalePrice() {
        Cookie cart = addToCart(null, 1);

        MvcTestResult result = quote(cart);

        assertThat(result).hasStatusOk();
        var json = assertThat(result).bodyJson();
        json.extractingPath("$.data.lines[0].productName").isEqualTo("Evo Runner");
        json.extractingPath("$.data.lines[0].sizeLabel").isEqualTo("42");
        json.extractingPath("$.data.lines[0].unitPrice.amount").isEqualTo(1_000_000);
        json.extractingPath("$.data.subtotal.amount").isEqualTo(1_000_000);
        json.extractingPath("$.data.shippingFee.amount").isEqualTo(30_000);
        json.extractingPath("$.data.total.amount").isEqualTo(1_030_000);
    }

    @Test
    void reachingThreshold_shipsFree() {
        Cookie cart = addToCart(null, 1);
        addToCart(cart, 1);

        MvcTestResult result = quote(cart);

        var json = assertThat(result).bodyJson();
        json.extractingPath("$.data.lines[0].quantity").isEqualTo(2);
        json.extractingPath("$.data.subtotal.amount").isEqualTo(2_000_000);
        json.extractingPath("$.data.shippingFee.amount").isEqualTo(0);
        json.extractingPath("$.data.total.amount").isEqualTo(2_000_000);
    }

    @Test
    void noCart_isConflictCartEmpty() {
        MvcTestResult result = quote(null);

        assertThat(result).hasStatus(HttpStatus.CONFLICT);
        assertThat(result).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("CART_EMPTY");
    }

    private Cookie addToCart(Cookie cart, int quantity) {
        var request =
                mvc.post()
                        .uri("/api/v1/cart/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"skuId\":\"" + size42 + "\",\"quantity\":" + quantity + "}");
        if (cart != null) {
            request = request.cookie(cart);
        }
        MvcTestResult result = request.exchange();
        assertThat(result).hasStatusOk();
        Cookie issued = result.getResponse().getCookie("cart_id");
        return issued != null ? issued : cart;
    }

    private MvcTestResult quote(Cookie cart) {
        var request =
                mvc.post()
                        .uri("/api/v1/checkout/quote")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"shippingMethod\":\"STANDARD\"}");
        if (cart != null) {
            request = request.cookie(cart);
        }
        return request.exchange();
    }
}
