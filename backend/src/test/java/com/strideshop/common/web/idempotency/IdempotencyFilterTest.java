package com.strideshop.common.web.idempotency;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletResponse;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.servlet.HandlerExceptionResolver;

import com.strideshop.common.domain.error.DomainException;

/** ORD-04: every branch of the key's life (docs/06 §4.3) without a database. */
class IdempotencyFilterTest {

    private static final Instant NOW = Instant.parse("2026-12-11T10:00:00Z");
    private static final UUID KEY = UUID.randomUUID();
    private static final String ENDPOINT = "POST /api/v1/checkout/orders";
    private static final String BODY = "{\"paymentMethod\":\"COD\"}";
    // SHA-256 of BODY
    private static final String HASH =
            HexFormat.of().formatHex(sha256(BODY.getBytes(StandardCharsets.UTF_8)));

    private IdempotencyStore store;
    private HandlerExceptionResolver resolver;
    private IdempotencyFilter filter;
    private MockHttpServletResponse response;

    @BeforeEach
    void setUp() {
        store = mock(IdempotencyStore.class);
        resolver = mock(HandlerExceptionResolver.class);
        filter = new IdempotencyFilter(store, resolver, Clock.fixed(NOW, ZoneOffset.UTC));
        response = new MockHttpServletResponse();
    }

    @Test
    void missingOrMalformedKey_isRejected_beforeTouchingTheStore() throws Exception {
        for (String key : new String[] {null, " ", "order-1"}) {
            FilterChain chain = mock(FilterChain.class);
            filter.doFilter(request(key), response, chain);

            verify(chain, never()).doFilter(any(), any());
        }
        assertThat(rejections(3)).allMatch(e -> e instanceof IdempotencyKeyRequiredException);
        verify(store, never()).claim(any(), any(), any(), any(), any(), any());
    }

    @Test
    void getRequests_areNotFiltered() throws Exception {
        MockHttpServletRequest get = request(null);
        get.setMethod("GET");
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(get, response, chain);

        verify(chain).doFilter(any(), any());
    }

    @Test
    void firstRequest_runs_seesTheSameBody_andItsResponseIsStored() throws Exception {
        when(store.claim(
                        KEY,
                        ENDPOINT,
                        HASH,
                        NOW,
                        NOW.minus(Duration.ofHours(24)),
                        NOW.minus(Duration.ofMinutes(2))))
                .thenReturn(true);
        FilterChain chain =
                (req, res) -> {
                    assertThat(new String(req.getInputStream().readAllBytes())).isEqualTo(BODY);
                    HttpServletResponse http = (HttpServletResponse) res;
                    http.setStatus(201);
                    http.setContentType("application/json");
                    http.setHeader("Location", "/api/v1/orders/SS-2026-000001");
                    http.addHeader("Set-Cookie", "order_access=abc; Path=/; HttpOnly");
                    http.addHeader("Set-Cookie", "other=1");
                    http.getWriter().write("{\"data\":{}}");
                };

        filter.doFilter(request(KEY.toString()), response, chain);

        verify(store)
                .complete(
                        KEY,
                        ENDPOINT,
                        201,
                        "application/json",
                        "/api/v1/orders/SS-2026-000001",
                        "{\"data\":{}}",
                        "order_access=abc; Path=/; HttpOnly\nother=1",
                        NOW);
        assertThat(response.getStatus()).isEqualTo(201);
        assertThat(response.getContentAsString()).isEqualTo("{\"data\":{}}");
    }

    @Test
    void businessError_isStoredToo() throws Exception {
        when(store.claim(any(), any(), any(), any(), any(), any())).thenReturn(true);

        filter.doFilter(request(KEY.toString()), response, (req, res) -> respond(res, 409));

        verify(store)
                .complete(eq(KEY), eq(ENDPOINT), eq(409), any(), any(), any(), isNull(), eq(NOW));
        verify(store, never()).release(any(), any());
    }

    @Test
    void serverError_releasesTheKey_soARetryRunsAgain() throws Exception {
        when(store.claim(any(), any(), any(), any(), any(), any())).thenReturn(true);

        filter.doFilter(request(KEY.toString()), response, (req, res) -> respond(res, 503));

        verify(store).release(KEY, ENDPOINT);
        verify(store, never()).complete(any(), any(), anyInt(), any(), any(), any(), any(), any());
    }

    @Test
    void unhandledException_releasesTheKey_andPropagates() {
        when(store.claim(any(), any(), any(), any(), any(), any())).thenReturn(true);

        assertThatThrownBy(
                        () ->
                                filter.doFilter(
                                        request(KEY.toString()),
                                        response,
                                        (req, res) -> {
                                            throw new IllegalStateException("boom");
                                        }))
                .isInstanceOf(IllegalStateException.class);
        verify(store).release(KEY, ENDPOINT);
    }

    @Test
    void responseCannotBeStored_clientStillGetsIt_andTheKeyStaysTaken() throws Exception {
        // REV-03: the order is committed by now; a 500 here would be a lie
        when(store.claim(any(), any(), any(), any(), any(), any())).thenReturn(true);
        doThrow(new IllegalStateException("database down"))
                .when(store)
                .complete(any(), any(), anyInt(), any(), any(), any(), any(), any());

        filter.doFilter(
                request(KEY.toString()),
                response,
                (req, res) -> {
                    respond(res, 201);
                    res.getWriter().write("{\"data\":{}}");
                });

        assertThat(response.getStatus()).isEqualTo(201);
        assertThat(response.getContentAsString()).isEqualTo("{\"data\":{}}");
        verify(store, never()).release(any(), any()); // a resend gets 409, never a second order
    }

    @Test
    void keyCannotBeReleased_clientStillGetsTheOriginalError() throws Exception {
        when(store.claim(any(), any(), any(), any(), any(), any())).thenReturn(true);
        doThrow(new IllegalStateException("database down")).when(store).release(any(), any());

        filter.doFilter(request(KEY.toString()), response, (req, res) -> respond(res, 503));
        assertThat(response.getStatus()).isEqualTo(503);

        assertThatThrownBy(
                        () ->
                                filter.doFilter(
                                        request(KEY.toString()),
                                        new MockHttpServletResponse(),
                                        (req, res) -> {
                                            throw new IllegalArgumentException("boom");
                                        }))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("boom");
    }

    @Test
    void sameKeyDifferentBody_isUnprocessable() throws Exception {
        claimedElsewhere(new IdempotencyRecord("0".repeat(64), true, 201, null, null, "{}", null));
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request(KEY.toString()), response, chain);

        verify(chain, never()).doFilter(any(), any());
        assertThat(rejections(1).getFirst()).isInstanceOf(IdempotencyKeyReusedException.class);
    }

    @Test
    void sameKeyStillRunning_isInProgress() throws Exception {
        claimedElsewhere(new IdempotencyRecord(HASH, false, null, null, null, null, null));

        filter.doFilter(request(KEY.toString()), response, mock(FilterChain.class));

        assertThat(rejections(1).getFirst()).isInstanceOf(RequestInProgressException.class);
    }

    @Test
    void keyReleasedBetweenClaimAndRead_isInProgress() throws Exception {
        when(store.claim(any(), any(), any(), any(), any(), any())).thenReturn(false);
        when(store.find(KEY, ENDPOINT)).thenReturn(Optional.empty());

        filter.doFilter(request(KEY.toString()), response, mock(FilterChain.class));

        assertThat(rejections(1).getFirst()).isInstanceOf(RequestInProgressException.class);
    }

    @Test
    void sameKeyDone_replaysStoredResponse_withoutRunningAgain() throws Exception {
        claimedElsewhere(
                new IdempotencyRecord(
                        HASH,
                        true,
                        201,
                        "application/json",
                        "/api/v1/orders/SS-2026-000001",
                        "{\"data\":{\"orderNumber\":\"SS-2026-000001\"}}",
                        "order_access=abc; Path=/; HttpOnly\nother=1"));
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request(KEY.toString()), response, chain);

        verify(chain, never()).doFilter(any(), any());
        assertThat(response.getStatus()).isEqualTo(201);
        assertThat(response.getHeader("Idempotent-Replayed")).isEqualTo("true");
        assertThat(response.getHeader("Location")).isEqualTo("/api/v1/orders/SS-2026-000001");
        assertThat(response.getHeader("Cache-Control")).isEqualTo("no-store");
        assertThat(response.getHeaders("Set-Cookie"))
                .containsExactly("order_access=abc; Path=/; HttpOnly", "other=1");
        assertThat(response.getContentType()).startsWith("application/json");
        assertThat(response.getContentAsString())
                .isEqualTo("{\"data\":{\"orderNumber\":\"SS-2026-000001\"}}");
    }

    private void claimedElsewhere(IdempotencyRecord record) {
        when(store.claim(any(), any(), anyString(), any(), any(), any())).thenReturn(false);
        when(store.find(KEY, ENDPOINT)).thenReturn(Optional.of(record));
    }

    private List<Exception> rejections(int times) {
        ArgumentCaptor<Exception> errors = ArgumentCaptor.forClass(Exception.class);
        verify(resolver, times(times)).resolveException(any(), any(), eq(null), errors.capture());
        assertThat(errors.getAllValues()).allMatch(e -> e instanceof DomainException);
        return errors.getAllValues();
    }

    private static void respond(ServletResponse res, int status) {
        ((HttpServletResponse) res).setStatus(status);
    }

    private static MockHttpServletRequest request(String key) {
        MockHttpServletRequest request =
                new MockHttpServletRequest("POST", "/api/v1/checkout/orders");
        if (key != null) {
            request.addHeader("Idempotency-Key", key);
        }
        request.setContentType("application/json");
        request.setContent(BODY.getBytes(StandardCharsets.UTF_8));
        return request;
    }

    private static byte[] sha256(byte[] bytes) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(bytes);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
