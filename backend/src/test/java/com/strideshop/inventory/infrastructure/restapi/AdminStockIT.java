package com.strideshop.inventory.infrastructure.restapi;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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
import com.strideshop.inventory.application.port.driven.StockItemRepositoryPort;
import com.strideshop.inventory.domain.model.StockItem;
import com.strideshop.support.IntegrationTest;

/** ADM-03 over HTTP: stock changes, the ledger says who and why, a resent request counts once. */
@IntegrationTest
class AdminStockIT {

    private static final String HEADER = "Idempotency-Key";

    @Autowired MockMvcTester mvc;
    @Autowired JwtEncoder encoder;
    @Autowired JdbcClient jdbc;
    @Autowired StockItemRepositoryPort stockItems;

    private final UUID admin = UUID.randomUUID();
    private UUID sku;

    /** Ten pairs, eight of them held for customers. */
    @BeforeEach
    void stock() {
        sku = UUID.randomUUID();
        stockItems.save(StockItem.builder().skuId(sku).onHand(10).reserved(8).build());
    }

    @AfterEach
    void cleanUp() {
        jdbc.sql("DELETE FROM common.idempotency_key").update();
        jdbc.sql("DELETE FROM inventory.inventory_movement").update();
        jdbc.sql("DELETE FROM inventory.stock_item").update();
    }

    @Test
    void receive_addsStock_andTheLedgerSaysWhoAndWhy() {
        MvcTestResult result = adjust(UUID.randomUUID(), "RECEIVE", "50", "Lô tháng 12");

        assertThat(result).hasStatusOk();
        assertThat(this.<Integer>read(result, "$.data.onHand")).isEqualTo(60);
        assertThat(this.<Integer>read(result, "$.data.reserved")).isEqualTo(8);
        assertThat(this.<Integer>read(result, "$.data.available")).isEqualTo(52);
        assertThat(ledger()).containsExactly("50|0|RECEIVE|" + admin + "|Lô tháng 12");
    }

    @Test
    void decreaseBeyondWhatIsFree_is409_andChangesNothing() {
        MvcTestResult result = adjust(UUID.randomUUID(), "ADJUST", "-3", "Kiểm kho");

        assertCode(result, HttpStatus.CONFLICT, "INSUFFICIENT_STOCK");
        assertThat(this.<Integer>read(result, "$.shortages[0].available")).isEqualTo(2);
        assertThat(onHand()).isEqualTo(10);
        assertThat(ledger()).isEmpty();
    }

    /** A double click, or a retry after the answer got lost. */
    @Test
    void sameRequestTwice_countsOnce() {
        UUID key = UUID.randomUUID();

        MvcTestResult first = adjust(key, "RECEIVE", "50", "Lô tháng 12");
        MvcTestResult second = adjust(key, "RECEIVE", "50", "Lô tháng 12");

        assertThat(first).hasStatusOk();
        assertThat(second).hasStatusOk().headers().hasValue("Idempotent-Replayed", "true");
        assertThat(this.<Integer>read(second, "$.data.onHand")).isEqualTo(60);
        assertThat(onHand()).isEqualTo(60);
        assertThat(ledger()).hasSize(1);
    }

    @Test
    void withoutIdempotencyKey_is400() {
        assertCode(
                adjust(null, "RECEIVE", "50", "Lô tháng 12"),
                HttpStatus.BAD_REQUEST,
                "IDEMPOTENCY_KEY_REQUIRED");
        assertThat(onHand()).isEqualTo(10);
    }

    @ParameterizedTest
    @CsvSource({
        "RECEIVE, -1, note, INVALID_STOCK_ADJUSTMENT",
        "ADJUST, 0, note, INVALID_STOCK_ADJUSTMENT",
        "ADJUST, 1, ' ', VALIDATION_FAILED",
        "ADJUST, 100001, note, VALIDATION_FAILED",
        "ADJUST, -100001, note, VALIDATION_FAILED",
        "RESERVE, 1, note, VALIDATION_FAILED"
    })
    void badInput_is400(String reason, String delta, String note, String code) {
        assertCode(adjust(UUID.randomUUID(), reason, delta, note), HttpStatus.BAD_REQUEST, code);
        assertThat(onHand()).isEqualTo(10);
    }

    @Test
    void unknownSku_is404() {
        sku = UUID.randomUUID();

        for (String delta : List.of("1", "-1")) {
            assertCode(
                    adjust(UUID.randomUUID(), "ADJUST", delta, "note"),
                    HttpStatus.NOT_FOUND,
                    "SKU_NOT_FOUND");
        }
    }

    private MvcTestResult adjust(UUID key, String reason, String delta, String note) {
        var request =
                mvc.post()
                        .uri("/api/v1/admin/skus/" + sku + "/stock-adjustments")
                        .header("Authorization", "Bearer " + adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                "{\"reason\":\"%s\",\"delta\":%s,\"note\":\"%s\"}"
                                        .formatted(reason, delta, note));
        return (key == null ? request : request.header(HEADER, key.toString())).exchange();
    }

    private int onHand() {
        return stockItems.findBySkuId(sku).orElseThrow().getOnHand();
    }

    private List<String> ledger() {
        return jdbc.sql(
                        "SELECT concat_ws('|', delta_on_hand, delta_reserved, reason, actor, note)"
                                + " FROM inventory.inventory_movement WHERE sku_id = ?")
                .param(sku)
                .query(String.class)
                .list();
    }

    private <T> T read(MvcTestResult result, String path) {
        return JsonPath.read(
                new String(result.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8),
                path);
    }

    private void assertCode(MvcTestResult result, HttpStatus status, String code) {
        assertThat(result).hasStatus(status);
        assertThat(this.<String>read(result, "$.code")).isEqualTo(code);
    }

    private String adminToken() {
        Instant now = Instant.now();
        return encoder.encode(
                        JwtEncoderParameters.from(
                                JwtClaimsSet.builder()
                                        .issuer("strideshop")
                                        .subject(admin.toString())
                                        .claim("roles", List.of("ADMIN"))
                                        .issuedAt(now)
                                        .expiresAt(now.plusSeconds(900))
                                        .build()))
                .getTokenValue();
    }
}
