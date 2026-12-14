package com.strideshop.identity.infrastructure.restapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.strideshop.support.IntegrationTest;
import com.zaxxer.hikari.HikariDataSource;

/** AUTH-01 (FR-ACC-01, NFR-SEC-01) through HTTP on a real PostgreSQL, with real BCrypt. */
@IntegrationTest
@ExtendWith(OutputCaptureExtension.class)
class RegisterAccountIT {

    private static final String PASSWORD = "giay chay bo 42";

    @Autowired MockMvcTester mvc;
    @Autowired JdbcClient jdbc;
    @Autowired HikariDataSource hikari;

    @AfterEach
    void cleanUp() {
        jdbc.sql("DELETE FROM identity.account").update();
    }

    @Test
    void register_storesACustomer_withABCryptHashOfCost12() {
        assertThat(register("An@Example.com", PASSWORD)).hasStatus(HttpStatus.CREATED);

        assertThat(
                        jdbc.sql("SELECT email || '|' || role FROM identity.account")
                                .query(String.class)
                                .single())
                .isEqualTo("an@example.com|CUSTOMER");
        assertThat(
                        jdbc.sql("SELECT password_hash FROM identity.account")
                                .query(String.class)
                                .single())
                .matches("\\{bcrypt}\\$2[aby]\\$12\\$.{53}");
    }

    @Test
    void sameEmailInAnotherCase_isTaken() {
        assertThat(register("an@example.com", PASSWORD)).hasStatus(HttpStatus.CREATED);

        MvcTestResult again = register("AN@EXAMPLE.COM", "mot mat khau khac");

        assertThat(again).hasStatus(HttpStatus.CONFLICT);
        assertThat(again).bodyJson().extractingPath("$.code").isEqualTo("EMAIL_TAKEN");
        assertThat(accounts()).isOne();
    }

    @Test
    void commonPassword_isRefused() {
        MvcTestResult result = register("an@example.com", "Password123");

        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("PASSWORD_TOO_COMMON");
        assertThat(accounts()).isZero();
    }

    /** The "is it taken" query runs before hashing, so all of them see a free address. */
    @Test
    void sameEmailAtTheSameInstant_exactlyOneAccount_everybodyElse409(CapturedOutput output)
            throws Exception {
        List<Integer> statuses = registerAtOnce(Collections.nCopies(8, "an@example.com"));

        assertThat(statuses).filteredOn(s -> s == 201).hasSize(1);
        assertThat(statuses).filteredOn(s -> s == 409).hasSize(7);
        assertThat(accounts()).isOne();
        // the race really reached the constraint, and PostgreSQL's "Key (email)=(…)" was not logged
        assertThat(output).contains("uk_account_email").doesNotContain("an@example.com");
    }

    /** Retro M3: more successful writers at once than pooled connections. */
    @Test
    void moreSignUpsThanPooledConnections_allSucceed() throws Exception {
        int people = 5 * hikari.getMaximumPoolSize();

        List<Integer> statuses =
                registerAtOnce(
                        IntStream.range(0, people)
                                .mapToObj(i -> "an" + i + "@example.com")
                                .toList());

        assertThat(statuses).hasSize(people).containsOnly(201);
        assertThat(accounts()).isEqualTo(people);
    }

    @Test
    void neitherPasswordNorEmail_reachTheLog(CapturedOutput output) {
        register("an@example.com", PASSWORD);
        register("an@example.com", PASSWORD); // 409
        register("an@example.com", "ngan"); // 400, too short

        assertThat(output)
                .contains("account.registered")
                .doesNotContain(PASSWORD)
                .doesNotContain("ngan\"")
                .doesNotContain("an@example.com");
    }

    @Test
    void schema_refusesPlainTextPasswords_unknownRoles_andUpperCaseEmails() {
        String hash = "{bcrypt}$2a$12$abcdefghijklmnopqrstuv";
        insert("ok@example.com", hash, "STAFF");

        assertThatThrownBy(() -> insert("a@example.com", PASSWORD, "CUSTOMER"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_account_password_hash");
        assertThatThrownBy(() -> insert("b@example.com", hash, "ROOT"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_account_role");
        assertThatThrownBy(() -> insert("OK@example.com", hash, "CUSTOMER"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_account_email_lower_case");
    }

    private void insert(String email, String hash, String role) {
        jdbc.sql(
                        "INSERT INTO identity.account (id, email, password_hash, role, created_at,"
                                + " updated_at) VALUES (?, ?, ?, ?, now(), now())")
                .params(UUID.randomUUID(), email, hash, role)
                .update();
    }

    private List<Integer> registerAtOnce(List<String> emails) throws Exception {
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Integer>> futures = new ArrayList<>();
        try (ExecutorService people = Executors.newVirtualThreadPerTaskExecutor()) {
            for (String email : emails) {
                futures.add(
                        people.submit(
                                () -> {
                                    go.await();
                                    return register(email, PASSWORD).getResponse().getStatus();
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

    private MvcTestResult register(String email, String password) {
        return mvc.post()
                .uri("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}")
                .exchange();
    }

    private long accounts() {
        return jdbc.sql("SELECT count(*) FROM identity.account").query(Long.class).single();
    }
}
