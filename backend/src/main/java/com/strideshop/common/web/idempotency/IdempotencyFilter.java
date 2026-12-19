package com.strideshop.common.web.idempotency;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpHeaders;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;
import org.springframework.web.util.ContentCachingResponseWrapper;

import com.strideshop.common.domain.error.DomainException;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * {@code Idempotency-Key} cho các endpoint tạo tài nguyên (FR-CHK-05, docs/06 §4.3, M3 plan D-3).
 * Chỉ chạy cho URL mà module đăng ký (ví dụ {@code CheckoutIdempotencyConfig}), method POST.
 *
 * <ol>
 *   <li>Thiếu key hoặc key không phải UUID → 400 {@code IDEMPOTENCY_KEY_REQUIRED}.
 *   <li>Giành khóa bằng {@code INSERT … ON CONFLICT DO NOTHING} (tự commit ngay). Khóa còn {@code
 *       IN_PROGRESS} quá {@link #ABANDONED_AFTER} là của request đã chết: giành lại.
 *   <li>Giành được → xử lý request bình thường, ghi lại response. Lỗi server (5xx) thì bỏ khóa để
 *       client thử lại; 2xx/4xx thì lưu, lần gửi lại nhận đúng response đó. Đặt đơn thành công thì
 *       response đã được lưu từ trước, trong transaction của đơn ({@link
 *       IdempotentResponseRecorder}, TD-14); lưu và bỏ khóa ở đây chỉ đụng tới khóa còn {@code
 *       IN_PROGRESS}. Không lưu được (DB lỗi đúng lúc đó) thì vẫn trả response thật cho client
 *       (REV-03).
 *   <li>Không giành được → đọc khóa: body khác → 422 {@code IDEMPOTENCY_KEY_REUSED}; chưa xong →
 *       409 {@code REQUEST_IN_PROGRESS}; xong rồi → trả lại response cũ, header {@code
 *       Idempotent-Replayed: true}.
 * </ol>
 *
 * <p>Lỗi của filter đi qua {@link HandlerExceptionResolver} để vẫn là problem+json do {@code
 * GlobalExceptionHandler} tạo, giống mọi lỗi khác.
 */
@Slf4j
@RequiredArgsConstructor
public class IdempotencyFilter extends OncePerRequestFilter {

    public static final String HEADER = "Idempotency-Key";
    public static final String REPLAYED_HEADER = "Idempotent-Replayed";

    /** FR-CHK-05: key được nhớ 24 giờ; quá hạn thì {@code IdempotencyKeyCleanupJob} xóa. */
    public static final Duration RETENTION = Duration.ofHours(24);

    /**
     * Khóa {@code IN_PROGRESS} lâu hơn chừng này là của request đã chết (app tắt giữa chừng,
     * REV-08): lần gửi lại cùng key được xử lý lại thay vì nhận 409 suốt 24 giờ. Đặt đơn chỉ mất
     * vài trăm ms.
     */
    public static final Duration ABANDONED_AFTER = Duration.ofMinutes(2);

    private final IdempotencyStore store;
    private final HandlerExceptionResolver exceptionResolver;
    private final Clock clock;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !"POST".equals(request.getMethod());
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Optional<UUID> key = parseKey(request.getHeader(HEADER));
        if (key.isEmpty()) {
            reject(request, response, new IdempotencyKeyRequiredException());
            return;
        }
        String endpoint = request.getMethod() + " " + request.getRequestURI();
        byte[] body = request.getInputStream().readAllBytes();
        String hash = sha256(body);
        Instant now = Instant.now(clock);

        if (!store.claim(
                key.get(), endpoint, hash, now, now.minus(RETENTION), now.minus(ABANDONED_AFTER))) {
            answerFromStore(request, response, key.get(), endpoint, hash);
            return;
        }
        request.setAttribute(
                IdempotentResponseRecorder.ATTRIBUTE,
                new IdempotentResponseRecorder.HeldKey(key.get(), endpoint));
        process(new CachedBodyRequest(request, body), response, chain, key.get(), endpoint);
    }

    /** Request này giữ khóa: chạy thật, rồi lưu hoặc bỏ khóa tùy kết quả. */
    private void process(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain chain,
            UUID key,
            String endpoint)
            throws ServletException, IOException {
        ContentCachingResponseWrapper captured = new ContentCachingResponseWrapper(response);
        try {
            chain.doFilter(request, captured);
        } catch (ServletException | IOException | RuntimeException e) {
            release(key, endpoint);
            throw e;
        }
        int status = captured.getStatus();
        if (status >= 500) {
            release(key, endpoint);
        } else {
            complete(key, endpoint, status, captured);
        }
        captured.copyBodyToResponse();
    }

    /**
     * Tới đây đơn đã commit: lưu key lỗi mà để exception bay ra thì khách nhận 500 cho một đơn đã
     * đặt xong. Ghi log error để người vận hành biết, còn khách vẫn nhận response thật.
     */
    private void complete(
            UUID key, String endpoint, int status, ContentCachingResponseWrapper captured) {
        try {
            store.complete(
                    key,
                    endpoint,
                    status,
                    captured.getContentType(),
                    captured.getHeader(HttpHeaders.LOCATION),
                    new String(captured.getContentAsByteArray(), StandardCharsets.UTF_8),
                    joinCookies(captured.getHeaders(HttpHeaders.SET_COOKIE)),
                    Instant.now(clock));
        } catch (RuntimeException e) {
            log.error("idempotency.complete.failed key={} endpoint={}", key, endpoint, e);
        }
    }

    /** Bỏ khóa lỗi thì giữ nguyên lỗi gốc cho client; khóa kẹt tới khi hết {@link #RETENTION}. */
    private void release(UUID key, String endpoint) {
        try {
            store.release(key, endpoint);
        } catch (RuntimeException e) {
            log.error("idempotency.release.failed key={} endpoint={}", key, endpoint, e);
        }
    }

    /** Có request khác giữ khóa này. */
    private void answerFromStore(
            HttpServletRequest request,
            HttpServletResponse response,
            UUID key,
            String endpoint,
            String hash)
            throws IOException {
        Optional<IdempotencyRecord> found = store.find(key, endpoint);
        if (found.isEmpty()) {
            // Người giữ vừa bỏ khóa (lỗi 5xx) giữa hai câu lệnh: coi như đang xử lý, client thử
            // lại.
            reject(request, response, new RequestInProgressException());
            return;
        }
        IdempotencyRecord record = found.get();
        if (!record.requestHash().equals(hash)) {
            reject(request, response, new IdempotencyKeyReusedException());
        } else if (!record.done()) {
            reject(request, response, new RequestInProgressException());
        } else {
            log.info("idempotency.replay endpoint={} status={}", endpoint, record.responseStatus());
            replay(response, record);
        }
    }

    private static void replay(HttpServletResponse response, IdempotencyRecord record)
            throws IOException {
        response.setStatus(record.responseStatus());
        response.setHeader(REPLAYED_HEADER, "true");
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        if (record.responseContentType() != null) {
            response.setContentType(record.responseContentType());
        }
        if (record.responseLocation() != null) {
            response.setHeader(HttpHeaders.LOCATION, record.responseLocation());
        }
        // Cookie cấp ở lần đầu (order_access, ORD-05): client mất response đầu vẫn nhận được.
        if (record.responseSetCookie() != null) {
            record.responseSetCookie()
                    .lines()
                    .forEach(cookie -> response.addHeader(HttpHeaders.SET_COOKIE, cookie));
        }
        if (record.responseBody() != null) {
            byte[] bytes = record.responseBody().getBytes(StandardCharsets.UTF_8);
            response.setContentLength(bytes.length);
            response.getOutputStream().write(bytes);
        }
    }

    private static String joinCookies(Collection<String> cookies) {
        return cookies.isEmpty() ? null : String.join("\n", cookies);
    }

    private void reject(
            HttpServletRequest request, HttpServletResponse response, DomainException error) {
        exceptionResolver.resolveException(request, response, null, error);
    }

    private static Optional<UUID> parseKey(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(UUID.fromString(raw.strip()));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private static String sha256(byte[] body) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(body));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is always available", e);
        }
    }

    /** Body đã đọc để băm; trả lại cho controller đọc lần nữa. */
    private static final class CachedBodyRequest extends HttpServletRequestWrapper {

        private final byte[] body;

        CachedBodyRequest(HttpServletRequest request, byte[] body) {
            super(request);
            this.body = body;
        }

        @Override
        public ServletInputStream getInputStream() {
            ByteArrayInputStream in = new ByteArrayInputStream(body);
            return new ServletInputStream() {
                @Override
                public int read() {
                    return in.read();
                }

                @Override
                public int read(byte[] b, int off, int len) {
                    return in.read(b, off, len);
                }

                @Override
                public boolean isFinished() {
                    return in.available() == 0;
                }

                @Override
                public boolean isReady() {
                    return true;
                }

                @Override
                public void setReadListener(ReadListener listener) {
                    throw new UnsupportedOperationException("Body is already buffered");
                }
            };
        }

        @Override
        public BufferedReader getReader() {
            return new BufferedReader(
                    new InputStreamReader(getInputStream(), StandardCharsets.UTF_8));
        }

        @Override
        public int getContentLength() {
            return body.length;
        }

        @Override
        public long getContentLengthLong() {
            return body.length;
        }
    }
}
