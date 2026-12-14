package com.strideshop.identity.infrastructure.restapi;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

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
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.jayway.jsonpath.JsonPath;
import com.strideshop.common.domain.util.SecretTokens;
import com.strideshop.identity.application.service.SessionLifecycle;
import com.strideshop.support.IntegrationTest;
import com.zaxxer.hikari.HikariDataSource;

/**
 * AUTH-02 (FR-ACC-02, M4 plan D-4) through HTTP on a real PostgreSQL. Time passes by moving the
 * rows into the past.
 */
@IntegrationTest
@ExtendWith(OutputCaptureExtension.class)
class SignInIT {

    private static final String EMAIL = "an@example.com";
    private static final String PASSWORD = "giay chay bo 42";

    @Autowired MockMvcTester mvc;
    @Autowired JdbcClient jdbc;
    @Autowired HikariDataSource hikari;
    @Autowired SessionLifecycle sessions;

    @BeforeEach
    void anHasAnAccount() {
        assertThat(post("register", PASSWORD)).hasStatus(HttpStatus.CREATED);
    }

    @AfterEach
    void cleanUp() {
        jdbc.sql("DELETE FROM identity.account").update(); // sessions and tokens go with it
    }

    @Test
    void signIn_thenMe_thenRefresh_thenSignOut() {
        MvcTestResult login = post("login", PASSWORD);
        assertThat(login).hasStatusOk();
        String r1 = cookieOf(login);

        assertThat(me(accessTokenOf(login)))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.data.email")
                .isEqualTo(EMAIL);

        MvcTestResult refreshed = refresh(r1);
        assertThat(refreshed).hasStatusOk();
        String r2 = cookieOf(refreshed);
        assertThat(r2).isNotEqualTo(r1); // both tokens are new
        assertThat(accessTokenOf(refreshed)).isNotEqualTo(accessTokenOf(login));
        assertThat(me(accessTokenOf(refreshed))).hasStatusOk();

        assertThat(mvc.post().uri("/api/v1/auth/logout").cookie(new Cookie("refresh_token", r2)))
                .hasStatus(HttpStatus.NO_CONTENT);
        assertEnded(refresh(r2));
    }

    @Test
    void wrongPassword_andUnknownEmail_lookTheSame() {
        MvcTestResult wrong = post("login", "mot mat khau khac");
        jdbc.sql("DELETE FROM identity.account").update();
        MvcTestResult unknown = post("login", PASSWORD);

        for (MvcTestResult result : List.of(wrong, unknown)) {
            assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
            assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("INVALID_CREDENTIALS");
            assertThat(result)
                    .bodyJson()
                    .extractingPath("$.detail")
                    .isEqualTo("Email or password is incorrect");
        }
    }

    @Test
    void onlyHashesAreStored() {
        String r1 = cookieOf(post("login", PASSWORD));

        assertThat(
                        jdbc.sql("SELECT token_hash FROM identity.refresh_token")
                                .query(String.class)
                                .list())
                .containsExactly(SecretTokens.hash(r1));
    }

    /** The thief: copied R1 two minutes ago, An has moved on to R2 since. */
    @Test
    void usedTokenComingBackLater_endsTheSessionForBoth() {
        String r1 = cookieOf(post("login", PASSWORD));
        String r2 = cookieOf(refresh(r1));
        passTime("2 minutes");

        assertEnded(refresh(r1)); // the thief gets nothing
        assertEnded(refresh(r2)); // and the newest token died with the session
        // proves the revocation was committed although the request itself failed
        assertThat(
                        jdbc.sql("SELECT revoked_at IS NOT NULL FROM identity.session")
                                .query(Boolean.class)
                                .single())
                .isTrue();
    }

    @Test
    void anotherBrowserOfTheSameAccount_staysSignedIn() {
        String laptop = cookieOf(post("login", PASSWORD));
        String phone = cookieOf(post("login", PASSWORD));
        refresh(laptop);
        passTime("2 minutes");

        assertEnded(refresh(laptop));

        assertThat(refresh(phone)).hasStatusOk();
    }

    /** Two tabs, or eight: one gets the new pair, the others are told to try again. */
    @Test
    void sameTokenAtTheSameInstant_oneWins_othersMayRetry_nobodyIsSignedOut() throws Exception {
        String r1 = cookieOf(post("login", PASSWORD));

        List<MvcTestResult> results = refreshAtOnce(Collections.nCopies(8, r1));

        List<MvcTestResult> winners =
                results.stream().filter(r -> r.getResponse().getStatus() == 200).toList();
        assertThat(winners).hasSize(1);
        assertThat(results)
                .filteredOn(r -> r.getResponse().getStatus() != 200)
                .hasSize(7)
                .allSatisfy(
                        r -> {
                            assertThat(r).hasStatus(HttpStatus.CONFLICT);
                            assertThat(r)
                                    .bodyJson()
                                    .extractingPath("$.code")
                                    .isEqualTo("REFRESH_RACED");
                        });
        // the losers retry with the cookie the winner received
        assertThat(refresh(cookieOf(winners.getFirst()))).hasStatusOk();
    }

    /** A slow third tab still holds R1 after the second one already turned R2 into R3. */
    @Test
    void slowTab_twoRotationsBehind_isStillARace() {
        String r1 = cookieOf(post("login", PASSWORD));
        String r2 = cookieOf(refresh(r1));
        String r3 = cookieOf(refresh(r2));

        assertThat(refresh(r1)).hasStatus(HttpStatus.CONFLICT);
        assertThat(refresh(r3)).hasStatusOk();
    }

    /** Retro M3: more successful writers at once than pooled connections. */
    @Test
    void moreSessionsThanPooledConnections_allRefresh() throws Exception {
        UUID account = jdbc.sql("SELECT id FROM identity.account").query(UUID.class).single();
        List<String> tokens = new ArrayList<>();
        for (int i = 0; i < 5 * hikari.getMaximumPoolSize(); i++) {
            tokens.add(sessions.open(account));
        }

        assertThat(refreshAtOnce(tokens))
                .hasSize(tokens.size())
                .allSatisfy(r -> assertThat(r).hasStatusOk());
    }

    @Test
    void expiredSession_unknownToken_andNoToken_allEnd() {
        String r1 = cookieOf(post("login", PASSWORD));
        jdbc.sql("UPDATE identity.session SET expires_at = now() - interval '1 second'").update();

        assertEnded(refresh(r1));
        assertEnded(refresh("made-up"));
        assertEnded(mvc.post().uri("/api/v1/auth/refresh").exchange());
    }

    @Test
    void everyRotation_startsTheSevenDaysAgain() {
        String r1 = cookieOf(post("login", PASSWORD));
        jdbc.sql("UPDATE identity.session SET expires_at = now() + interval '1 hour'").update();

        assertThat(refresh(r1)).hasStatusOk();

        assertThat(
                        jdbc.sql(
                                        "SELECT expires_at > now() + interval '6 days 23 hours'"
                                                + " FROM identity.session")
                                .query(Boolean.class)
                                .single())
                .isTrue();
    }

    @Test
    void roleChange_takesEffectAtTheNextRefresh() {
        String r1 = cookieOf(post("login", PASSWORD));
        jdbc.sql("UPDATE identity.account SET role = 'STAFF'").update();

        assertThat(refresh(r1)).bodyJson().extractingPath("$.data.account.role").isEqualTo("STAFF");
    }

    @Test
    void deletedAccount_losesItsSession_andItsAccessTokenOpensNothing() {
        MvcTestResult login = post("login", PASSWORD);
        jdbc.sql("DELETE FROM identity.account").update();

        assertEnded(refresh(cookieOf(login)));
        assertThat(me(accessTokenOf(login))).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void neitherTokensNorPasswords_reachTheLog(CapturedOutput output) {
        MvcTestResult login = post("login", PASSWORD);
        String r1 = cookieOf(login);
        String r2 = cookieOf(refresh(r1));
        passTime("2 minutes");
        refresh(r1);

        assertThat(output)
                .contains("session.opened", "session.token-reused")
                .doesNotContain(PASSWORD)
                .doesNotContain(EMAIL)
                .doesNotContain(r1)
                .doesNotContain(r2)
                .doesNotContain(accessTokenOf(login));
    }

    private static void assertEnded(MvcTestResult result) {
        assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("SESSION_ENDED");
    }

    private void passTime(String interval) {
        jdbc.sql("UPDATE identity.refresh_token SET used_at = used_at - CAST(? AS interval)")
                .param(interval)
                .update();
    }

    private List<MvcTestResult> refreshAtOnce(List<String> tokens) throws Exception {
        CountDownLatch go = new CountDownLatch(1);
        List<Future<MvcTestResult>> futures = new ArrayList<>();
        try (ExecutorService tabs = Executors.newVirtualThreadPerTaskExecutor()) {
            for (String token : tokens) {
                futures.add(
                        tabs.submit(
                                () -> {
                                    go.await();
                                    return refresh(token);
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

    private MvcTestResult refresh(String token) {
        return mvc.post()
                .uri("/api/v1/auth/refresh")
                .cookie(new Cookie("refresh_token", token))
                .exchange();
    }

    private MvcTestResult me(String accessToken) {
        return mvc.get()
                .uri("/api/v1/me")
                .header("Authorization", "Bearer " + accessToken)
                .exchange();
    }

    private MvcTestResult post(String action, String password) {
        return mvc.post()
                .uri("/api/v1/auth/" + action)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + EMAIL + "\",\"password\":\"" + password + "\"}")
                .exchange();
    }

    private static String cookieOf(MvcTestResult result) {
        return result.getResponse().getCookie("refresh_token").getValue();
    }

    private static String accessTokenOf(MvcTestResult result) {
        return JsonPath.read(
                new String(result.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8),
                "$.data.accessToken");
    }
}
