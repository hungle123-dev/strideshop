package com.strideshop.identity.infrastructure.restapi;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

import jakarta.mail.internet.MimeMessage;
import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.strideshop.common.domain.util.SecretTokens;
import com.strideshop.support.AsyncTasks;
import com.strideshop.support.IntegrationTest;
import com.strideshop.support.SentMails;
import com.zaxxer.hikari.HikariDataSource;

/**
 * AUTH-03 (FR-ACC-04, M4 plan D-12) through HTTP on a real PostgreSQL; SMTP is {@link SentMails}.
 */
@IntegrationTest
@ExtendWith(OutputCaptureExtension.class)
class PasswordResetIT {

    private static final String EMAIL = "an@example.com";
    private static final String OLD_PASSWORD = "giay chay bo 42";
    private static final String NEW_PASSWORD = "giay chay bo moi";
    private static final Pattern LINK =
            Pattern.compile("(\\S+/reset-password)#token=([A-Za-z0-9_-]{43})");

    @Autowired MockMvcTester mvc;
    @Autowired JdbcClient jdbc;
    @Autowired HikariDataSource hikari;
    @Autowired AsyncTasks async;
    @Autowired SentMails mails;
    @Autowired PasswordEncoder passwordEncoder;

    @BeforeEach
    void anHasAnAccount() {
        mails.clear();
        assertThat(auth("register", EMAIL, OLD_PASSWORD)).hasStatus(HttpStatus.CREATED);
    }

    @AfterEach
    void cleanUp() {
        async.awaitIdle();
        jdbc.sql("DELETE FROM identity.account").update(); // sessions and links go with it
    }

    @Test
    void forgot_thenReset_newPasswordWorks_oldOneDoesNot_everySessionHasEnded() {
        String laptop = refreshCookieOf(auth("login", EMAIL, OLD_PASSWORD));
        String phone = refreshCookieOf(auth("login", EMAIL, OLD_PASSWORD));

        assertThat(forgot(EMAIL)).hasStatus(HttpStatus.ACCEPTED);
        MimeMessage mail = onlyMail();
        assertThat(SentMails.recipient(mail)).isEqualTo(EMAIL);
        assertThat(reset(tokenIn(mail), NEW_PASSWORD)).hasStatus(HttpStatus.NO_CONTENT);

        assertThat(auth("login", EMAIL, OLD_PASSWORD)).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(auth("login", EMAIL, NEW_PASSWORD)).hasStatusOk();
        for (String stolenOrNot : List.of(laptop, phone)) {
            MvcTestResult refreshed = refresh(stolenOrNot);
            assertThat(refreshed).hasStatus(HttpStatus.UNAUTHORIZED);
            assertThat(refreshed).bodyJson().extractingPath("$.code").isEqualTo("SESSION_ENDED");
        }
    }

    /** Acceptance: the address comes from configuration, never from the request. */
    @Test
    void linkPointsAtTheConfiguredWeb_whateverHostTheRequestClaims() {
        assertThat(
                        mvc.post()
                                .uri("https://evil.example/api/v1/auth/password/forgot")
                                .header("Host", "evil.example")
                                .header("X-Forwarded-Host", "evil.example")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"email\":\"" + EMAIL + "\"}"))
                .hasStatus(HttpStatus.ACCEPTED);

        Matcher link = LINK.matcher(SentMails.text(onlyMail()));
        assertThat(link.find()).isTrue();
        assertThat(link.group(1)).isEqualTo("http://localhost:3000/reset-password");
    }

    @Test
    void unknownEmail_isAcceptedTheSame_butNothingIsSentOrStored() {
        MvcTestResult unknown = forgot("ai.do@example.com");

        assertThat(unknown).hasStatus(HttpStatus.ACCEPTED);
        async.awaitIdle();
        assertThat(mails.all()).isEmpty();
        assertThat(links()).isZero();
    }

    @Test
    void onlyTheHashIsStored_andTheLinkLastsThirtyMinutes() {
        forgot(EMAIL);
        String token = tokenIn(onlyMail());

        assertThat(
                        jdbc.sql(
                                        "SELECT token_hash FROM identity.password_reset WHERE"
                                            + " expires_at BETWEEN now() + interval '29 minutes'"
                                            + " AND now() + interval '30 minutes'")
                                .query(String.class)
                                .single())
                .isEqualTo(SecretTokens.hash(token));
    }

    @Test
    void usedLink_cannotBeUsedAgain() {
        forgot(EMAIL);
        String token = tokenIn(onlyMail());
        reset(token, NEW_PASSWORD);

        assertInvalid(reset(token, "mot mat khau khac nua"));
        assertThat(auth("login", EMAIL, NEW_PASSWORD)).hasStatusOk();
    }

    @Test
    void expiredLink_isRefused_andThePasswordStays() {
        forgot(EMAIL);
        String token = tokenIn(onlyMail());
        jdbc.sql("UPDATE identity.password_reset SET expires_at = now() - interval '1 second'")
                .update();

        assertInvalid(reset(token, NEW_PASSWORD));
        assertThat(auth("login", EMAIL, OLD_PASSWORD)).hasStatusOk();
    }

    @Test
    void askingAgain_replacesTheLink_onlyTheNewestEmailWorks() {
        forgot(EMAIL);
        String first = tokenIn(onlyMail());
        mails.clear();
        forgot(EMAIL);
        String second = tokenIn(onlyMail());

        assertThat(links()).isOne();
        assertInvalid(reset(first, NEW_PASSWORD));
        assertThat(reset(second, NEW_PASSWORD)).hasStatus(HttpStatus.NO_CONTENT);
    }

    @Test
    void madeUpLink_isRefused() {
        assertInvalid(reset("x".repeat(43), NEW_PASSWORD));
    }

    @Test
    void commonPassword_isRefused_andTheLinkStillWorks() {
        forgot(EMAIL);
        String token = tokenIn(onlyMail());

        MvcTestResult common = reset(token, "password123");
        assertThat(common).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(common).bodyJson().extractingPath("$.code").isEqualTo("PASSWORD_TOO_COMMON");

        assertThat(reset(token, NEW_PASSWORD)).hasStatus(HttpStatus.NO_CONTENT);
    }

    /** Acceptance: the same link twice (or eight times) at the same instant → exactly one wins. */
    @Test
    void sameLinkAtTheSameInstant_exactlyOnePasswordIsSet() throws Exception {
        forgot(EMAIL);
        String token = tokenIn(onlyMail());
        List<String> passwords =
                IntStream.range(0, 8).mapToObj(i -> NEW_PASSWORD + " " + i).toList();

        List<MvcTestResult> results =
                atOnce(
                        passwords.stream()
                                .map(p -> (Callable<MvcTestResult>) () -> reset(token, p)));

        assertThat(results).filteredOn(r -> r.getResponse().getStatus() == 204).hasSize(1);
        assertThat(results)
                .filteredOn(r -> r.getResponse().getStatus() != 204)
                .hasSize(7)
                .allSatisfy(PasswordResetIT::assertInvalid);
        String hash =
                jdbc.sql("SELECT password_hash FROM identity.account").query(String.class).single();
        assertThat(passwords).filteredOn(p -> passwordEncoder.matches(p, hash)).hasSize(1);
    }

    /** Retro M3: more successful writers at once than pooled connections. */
    @Test
    void moreResetsThanPooledConnections_allSucceed() throws Exception {
        int people = 5 * hikari.getMaximumPoolSize();
        String hash = passwordEncoder.encode(OLD_PASSWORD); // once: BCrypt takes ~0.25 s each
        List<String> emails =
                IntStream.range(0, people).mapToObj(i -> "an" + i + "@example.com").toList();
        for (String email : emails) {
            jdbc.sql(
                            "INSERT INTO identity.account (id, email, password_hash, role,"
                                    + " created_at, updated_at) VALUES (?, ?, ?, 'CUSTOMER', now(),"
                                    + " now())")
                    .params(UUID.randomUUID(), email, hash)
                    .update();
        }
        mails.clear();

        assertThat(atOnce(emails.stream().<Callable<MvcTestResult>>map(e -> () -> forgot(e))))
                .allSatisfy(r -> assertThat(r).hasStatus(HttpStatus.ACCEPTED));
        async.awaitIdle();
        assertThat(mails.all()).hasSize(people);

        List<String> tokens = mails.all().stream().map(PasswordResetIT::tokenIn).toList();
        assertThat(
                        atOnce(
                                tokens.stream()
                                        .<Callable<MvcTestResult>>map(
                                                t -> () -> reset(t, NEW_PASSWORD))))
                .hasSize(people)
                .allSatisfy(r -> assertThat(r).hasStatus(HttpStatus.NO_CONTENT));
    }

    @Test
    void neitherTokenNorEmailNorPassword_reachTheLog(CapturedOutput output) {
        forgot(EMAIL);
        String token = tokenIn(onlyMail());
        reset(token, NEW_PASSWORD);
        forgot("ai.do@example.com");
        async.awaitIdle();

        assertThat(output)
                .contains("password.reset-requested", "password.reset-mail.sent", "password.reset")
                .doesNotContain(token)
                .doesNotContain(SecretTokens.hash(token))
                .doesNotContain(EMAIL)
                .doesNotContain("ai.do@example.com")
                .doesNotContain(NEW_PASSWORD);
    }

    private static void assertInvalid(MvcTestResult result) {
        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("RESET_TOKEN_INVALID");
    }

    private MimeMessage onlyMail() {
        async.awaitIdle();
        assertThat(mails.all()).hasSize(1);
        return mails.all().getFirst();
    }

    private static String tokenIn(MimeMessage mail) {
        Matcher link = LINK.matcher(SentMails.text(mail));
        assertThat(link.find()).as("a reset link in the email").isTrue();
        return link.group(2);
    }

    private int links() {
        return jdbc.sql("SELECT count(*) FROM identity.password_reset")
                .query(Integer.class)
                .single();
    }

    private <T> List<T> atOnce(java.util.stream.Stream<Callable<T>> calls) throws Exception {
        CountDownLatch go = new CountDownLatch(1);
        List<Future<T>> futures = new ArrayList<>();
        try (ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor()) {
            calls.forEach(
                    call ->
                            futures.add(
                                    pool.submit(
                                            () -> {
                                                go.await();
                                                return call.call();
                                            })));
            go.countDown();
        }
        List<T> results = new ArrayList<>();
        for (Future<T> future : futures) {
            results.add(future.get());
        }
        return Collections.unmodifiableList(results);
    }

    private MvcTestResult forgot(String email) {
        return mvc.post()
                .uri("/api/v1/auth/password/forgot")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\"}")
                .exchange();
    }

    private MvcTestResult reset(String token, String password) {
        return mvc.post()
                .uri("/api/v1/auth/password/reset")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"" + token + "\",\"password\":\"" + password + "\"}")
                .exchange();
    }

    private MvcTestResult auth(String action, String email, String password) {
        return mvc.post()
                .uri("/api/v1/auth/" + action)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}")
                .exchange();
    }

    private MvcTestResult refresh(String token) {
        return mvc.post()
                .uri("/api/v1/auth/refresh")
                .cookie(new Cookie("refresh_token", token))
                .exchange();
    }

    private static String refreshCookieOf(MvcTestResult result) {
        return result.getResponse().getCookie("refresh_token").getValue();
    }
}
