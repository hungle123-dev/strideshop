package com.strideshop.common.web.idempotency;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

import lombok.RequiredArgsConstructor;
import tools.jackson.databind.json.JsonMapper;

/**
 * Lưu response theo {@code Idempotency-Key} <b>trong transaction nghiệp vụ</b> (TD-14): đơn và câu
 * trả lời cho key cùng commit. App chết ngay sau commit thì khách gửi lại vẫn nhận đúng mã đơn,
 * không kẹt ở 409 tới 24 giờ.
 *
 * <p>Response ở đây phải giống hệt cái controller sẽ trả, nên cả hai phải dựng bằng cùng một hàm.
 */
@Component
@RequiredArgsConstructor
public class IdempotentResponseRecorder {

    /** Khóa mà request này đang giữ; {@link IdempotencyFilter} đặt vào request. */
    record HeldKey(UUID key, String endpoint) {}

    static final String ATTRIBUTE = IdempotentResponseRecorder.class.getName();

    private final IdempotencyStore store;
    private final JsonMapper json;
    private final Clock clock;

    /** Không làm gì khi việc này không đến từ một request có {@code Idempotency-Key}. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(ResponseEntity<?> response) {
        RequestAttributes request = RequestContextHolder.getRequestAttributes();
        if (request == null
                || !(request.getAttribute(ATTRIBUTE, RequestAttributes.SCOPE_REQUEST)
                        instanceof HeldKey held)) {
            return;
        }
        HttpHeaders headers = response.getHeaders();
        List<String> cookies = headers.getOrDefault(HttpHeaders.SET_COOKIE, List.of());
        store.complete(
                held.key(),
                held.endpoint(),
                response.getStatusCode().value(),
                Objects.toString(headers.getContentType(), null),
                headers.getFirst(HttpHeaders.LOCATION),
                json.writeValueAsString(response.getBody()),
                cookies.isEmpty() ? null : String.join("\n", cookies),
                Instant.now(clock));
    }
}
