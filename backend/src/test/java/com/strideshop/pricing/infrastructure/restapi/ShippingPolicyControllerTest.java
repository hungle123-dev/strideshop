package com.strideshop.pricing.infrastructure.restapi;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Currency;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.strideshop.common.domain.model.Money;
import com.strideshop.pricing.application.service.GetShippingPolicyService;
import com.strideshop.pricing.domain.model.ShippingPolicy;

/**
 * REV-07 U-12: the web shows the numbers the server charges, from one place. The policy here is
 * what {@code PricingConfiguration} builds from {@code strideshop.pricing.shipping}.
 */
@WebMvcTest(ShippingPolicyController.class)
@Import({GetShippingPolicyService.class, ShippingPolicyControllerTest.Policy.class})
class ShippingPolicyControllerTest {

    static class Policy {
        @org.springframework.context.annotation.Bean
        ShippingPolicy shippingPolicy() {
            Currency vnd = Currency.getInstance("VND");
            return new ShippingPolicy(Money.ofMinor(2_000_000, vnd), Money.ofMinor(30_000, vnd));
        }
    }

    @Autowired MockMvcTester mvc;

    @Test
    void showsTheFlatFeeAndTheFreeThreshold_cachedForFiveMinutes() {
        var result = mvc.get().uri("/api/v1/checkout/shipping-policy").exchange();

        assertThat(result).hasStatusOk();
        var json = assertThat(result).bodyJson();
        json.extractingPath("$.data.flatFee.amount").isEqualTo(30_000);
        json.extractingPath("$.data.flatFee.currency").isEqualTo("VND");
        json.extractingPath("$.data.freeThreshold.amount").isEqualTo(2_000_000);
        assertThat(result.getResponse().getHeader(HttpHeaders.CACHE_CONTROL))
                .isEqualTo("max-age=300, public");
    }
}
