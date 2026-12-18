package com.strideshop.customer.infrastructure.restapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Function;
import java.util.stream.IntStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.support.TransactionTemplate;

import com.strideshop.support.IntegrationTest;
import com.zaxxer.hikari.HikariDataSource;

/** CUS-01 (FR-ACC-05) through HTTP on a real PostgreSQL: ownership, limit, one default, races. */
@IntegrationTest
class AddressBookIT {

    private static final String URI = "/api/v1/me/addresses";

    @Autowired MockMvcTester mvc;
    @Autowired JwtEncoder encoder;
    @Autowired JdbcClient jdbc;
    @Autowired HikariDataSource hikari;
    @Autowired TransactionTemplate transactions;

    private final UUID an = UUID.randomUUID();
    private final UUID binh = UUID.randomUUID();

    @AfterEach
    void cleanUp() {
        jdbc.sql("DELETE FROM customer.address_book").update();
    }

    @Test
    void notSignedIn_is401() {
        assertThat(mvc.get().uri(URI)).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void newAccount_hasAnEmptyBook_andReadingItWritesNothing() {
        assertThat(as(an, mvc.get().uri(URI)))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.data.addresses")
                .asArray()
                .isEmpty();
        assertThat(books()).isZero();
    }

    @Test
    void add_edit_remove_keepExactlyOneDefault() {
        String first = idOf(add(an, "An", false), 0);
        MvcTestResult second = add(an, "Binh", true);
        assertThat(second).hasStatus(HttpStatus.CREATED);
        assertThat(second)
                .bodyJson()
                .extractingPath("$.data.addresses[*].fullName")
                .asArray()
                .containsExactly("Binh", "An"); // the default first
        String secondId = idOf(second, 0);

        assertThat(
                        as(
                                an,
                                mvc.put()
                                        .uri(URI + "/" + first)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(body("An Moi", true))))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.data.addresses[0].fullName")
                .isEqualTo("An Moi");

        // Removing the default hands it to the oldest address left
        add(an, "Chi", false);
        MvcTestResult removed = as(an, mvc.delete().uri(URI + "/" + first));
        assertThat(removed)
                .bodyJson()
                .extractingPath("$.data.addresses[*].fullName")
                .asArray()
                .containsExactly("Binh", "Chi");
        assertThat(idOf(removed, 0)).isEqualTo(secondId);
        assertThat(
                        jdbc.sql("SELECT default_address_id FROM customer.address_book")
                                .query(UUID.class)
                                .single())
                .hasToString(secondId);
    }

    @Test
    void someoneElsesAddress_isNotFound_andUntouched() {
        String ansAddress = idOf(add(an, "An", false), 0);

        for (MvcTestResult result :
                List.of(
                        as(
                                binh,
                                mvc.put()
                                        .uri(URI + "/" + ansAddress)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(body("Binh", true))),
                        as(binh, mvc.delete().uri(URI + "/" + ansAddress)))) {
            assertThat(result)
                    .hasStatus(HttpStatus.NOT_FOUND)
                    .bodyJson()
                    .extractingPath("$.code")
                    .isEqualTo("ADDRESS_NOT_FOUND");
        }
        assertThat(as(binh, mvc.get().uri(URI)))
                .bodyJson()
                .extractingPath("$.data.addresses")
                .asArray()
                .isEmpty();
        assertThat(as(an, mvc.get().uri(URI)))
                .bodyJson()
                .extractingPath("$.data.addresses[0].fullName")
                .isEqualTo("An");
    }

    @Test
    void eleventhAddress_is409() {
        IntStream.range(0, 10).forEach(i -> add(an, "An " + i, false));

        assertThat(add(an, "Over", false))
                .hasStatus(HttpStatus.CONFLICT)
                .bodyJson()
                .extractingPath("$.code")
                .isEqualTo("ADDRESS_BOOK_FULL");
        assertThat(addresses(an)).isEqualTo(10);
    }

    /** The lock on the book makes adds run one at a time: the limit holds under a burst. */
    @Test
    void twentyAddsAtOnce_toOneBook_exactlyTenLand_withOneDefault() throws Exception {
        List<Integer> statuses =
                atOnce(20, i -> add(an, "An " + i, true).getResponse().getStatus());

        assertThat(statuses.stream().filter(s -> s == 201)).hasSize(10);
        assertThat(statuses.stream().filter(s -> s == 409)).hasSize(10);
        assertThat(addresses(an)).isEqualTo(10);
        assertThat(
                        jdbc.sql(
                                        "SELECT count(*) FROM customer.address a JOIN"
                                            + " customer.address_book b ON b.default_address_id ="
                                            + " a.id WHERE b.account_id = :id")
                                .param("id", an)
                                .query(Long.class)
                                .single())
                .isOne();
    }

    /** Retro M3: more successful writers at once than pooled connections. */
    @Test
    void moreFirstAddressesThanPooledConnections_allSucceed() throws Exception {
        int people = 5 * hikari.getMaximumPoolSize();
        List<UUID> accounts = IntStream.range(0, people).mapToObj(i -> UUID.randomUUID()).toList();

        List<Integer> statuses =
                atOnce(
                        people,
                        i -> add(accounts.get(i), "Khach " + i, false).getResponse().getStatus());

        assertThat(statuses).hasSize(people).containsOnly(201);
        assertThat(books()).isEqualTo(people);
    }

    @Test
    void schema_refusesADefaultFromAnotherBook_andAnUnnormalisedPhone() {
        String ansAddress = idOf(add(an, "An", false), 0);
        add(binh, "Binh", false);

        assertThatThrownBy(
                        () ->
                                transactions.executeWithoutResult(
                                        tx ->
                                                jdbc.sql(
                                                                "UPDATE customer.address_book SET"
                                                                    + " default_address_id ="
                                                                    + " :address WHERE account_id ="
                                                                    + " :account")
                                                        .param(
                                                                "address",
                                                                UUID.fromString(ansAddress))
                                                        .param("account", binh)
                                                        .update()))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("fk_address_book_default");
        assertThatThrownBy(
                        () ->
                                jdbc.sql(
                                                "UPDATE customer.address SET phone = '090 123 456'"
                                                        + " WHERE id = :id")
                                        .param("id", UUID.fromString(ansAddress))
                                        .update())
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_address_phone");
    }

    private List<Integer> atOnce(int count, Function<Integer, Integer> call) throws Exception {
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Integer>> futures = new ArrayList<>();
        try (ExecutorService people = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < count; i++) {
                int n = i;
                futures.add(
                        people.submit(
                                () -> {
                                    go.await();
                                    return call.apply(n);
                                }));
            }
            go.countDown();
        }
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> future : futures) {
            statuses.add(future.get());
        }
        return statuses;
    }

    private MvcTestResult add(UUID account, String name, boolean makeDefault) {
        return as(
                account,
                mvc.post()
                        .uri(URI)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(name, makeDefault)));
    }

    private static String body(String name, boolean makeDefault) {
        return """
        {"fullName":"%s","phone":"0901234567","line1":"1 Le Loi","district":"Quan 1",
         "ward":"Phuong 1","province":"HCM","makeDefault":%s}
        """
                .formatted(name, makeDefault);
    }

    private MvcTestResult as(UUID account, MockMvcTester.MockMvcRequestBuilder request) {
        return request.header("Authorization", "Bearer " + token(account)).exchange();
    }

    private static String idOf(MvcTestResult result, int index) {
        try {
            return com.jayway.jsonpath.JsonPath.read(
                    result.getResponse().getContentAsString(),
                    "$.data.addresses[" + index + "].id");
        } catch (java.io.UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }

    private long books() {
        return jdbc.sql("SELECT count(*) FROM customer.address_book").query(Long.class).single();
    }

    private long addresses(UUID account) {
        return jdbc.sql("SELECT count(*) FROM customer.address WHERE account_id = :id")
                .param("id", account)
                .query(Long.class)
                .single();
    }

    private String token(UUID account) {
        Instant now = Instant.now();
        return encoder.encode(
                        JwtEncoderParameters.from(
                                JwtClaimsSet.builder()
                                        .issuer("strideshop")
                                        .subject(account.toString())
                                        .claim("roles", List.of("CUSTOMER"))
                                        .issuedAt(now)
                                        .expiresAt(now.plusSeconds(900))
                                        .build()))
                .getTokenValue();
    }
}
