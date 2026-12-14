package com.strideshop.common.web;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.slf4j.MDC;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import com.strideshop.common.domain.error.DomainException;
import com.strideshop.common.domain.error.ForbiddenException;
import com.strideshop.common.domain.error.ResourceConflictException;
import com.strideshop.common.domain.error.ResourceNotFoundException;
import com.strideshop.common.domain.error.ServiceUnavailableException;
import com.strideshop.common.domain.error.UnauthenticatedException;
import com.strideshop.common.domain.error.UnprocessableException;

import lombok.extern.slf4j.Slf4j;

/**
 * Đổi mọi lỗi thành {@code application/problem+json} theo docs/06 §3: {@code type}, {@code title},
 * {@code status}, {@code detail}, {@code instance}, cộng {@code code} (mã ổn định frontend dựa vào)
 * và {@code requestId}. Lỗi validate có thêm {@code errors}.
 *
 * <ul>
 *   <li>Lỗi nghiệp vụ ({@link DomainException}): status theo nhánh exception, {@code code} của nó.
 *   <li>Lỗi Spring MVC (JSON hỏng, sai kiểu tham số, sai method…): kế thừa {@link
 *       ResponseEntityExceptionHandler}, {@code code} suy từ status.
 *   <li>Hai request cùng sửa một bản ghi (optimistic lock, TD-08): 409 {@code
 *       CONCURRENT_MODIFICATION}, client tải lại rồi thử lại.
 *   <li>Lỗi khác: 500 {@code INTERNAL_ERROR}, không lộ message hay stack trace ra ngoài.
 * </ul>
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    static final String TYPE_PREFIX = "https://strideshop.dev/errors/";

    /** Mã cho lỗi kỹ thuật, không có exception nghiệp vụ riêng. */
    private static final Map<Integer, String> CODE_BY_STATUS =
            Map.of(
                    400, "VALIDATION_FAILED",
                    404, "NOT_FOUND",
                    405, "METHOD_NOT_ALLOWED",
                    406, "NOT_ACCEPTABLE",
                    409, "CONFLICT",
                    413, "PAYLOAD_TOO_LARGE",
                    415, "UNSUPPORTED_MEDIA_TYPE",
                    422, "UNPROCESSABLE",
                    500, "INTERNAL_ERROR",
                    503, "SERVICE_UNAVAILABLE");

    @ExceptionHandler(DomainException.class)
    public ResponseEntity<Object> handleDomain(DomainException ex, WebRequest request) {
        HttpStatus status =
                switch (ex) {
                    case UnauthenticatedException e -> HttpStatus.UNAUTHORIZED;
                    case ForbiddenException e -> HttpStatus.FORBIDDEN;
                    case ResourceNotFoundException e -> HttpStatus.NOT_FOUND;
                    case ResourceConflictException e -> HttpStatus.CONFLICT;
                    case UnprocessableException e -> HttpStatus.UNPROCESSABLE_CONTENT;
                    case ServiceUnavailableException e -> HttpStatus.SERVICE_UNAVAILABLE;
                    default -> HttpStatus.BAD_REQUEST;
                };
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, ex.getMessage());
        problem.setProperty("code", ex.getCode());
        ex.details().forEach(problem::setProperty);
        return handleExceptionInternal(ex, problem, new HttpHeaders(), status, request);
    }

    /**
     * Cột {@code version} không còn khớp: một request khác (tab khác, webhook và job hết hạn…) đã
     * ghi trước. Không lộ tên bảng hay id trong message.
     */
    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ResponseEntity<Object> handleConcurrentModification(
            OptimisticLockingFailureException ex, WebRequest request) {
        log.info("Concurrent modification: {}", ex.getMessage());
        ProblemDetail problem =
                ProblemDetail.forStatusAndDetail(
                        HttpStatus.CONFLICT,
                        "Changed by another request at the same time; reload and try again.");
        problem.setProperty("code", "CONCURRENT_MODIFICATION");
        return handleExceptionInternal(
                ex, problem, new HttpHeaders(), HttpStatus.CONFLICT, request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Object> handleUnexpected(Exception ex, WebRequest request) {
        log.error("Unhandled exception", ex);
        ProblemDetail problem =
                ProblemDetail.forStatusAndDetail(
                        HttpStatus.INTERNAL_SERVER_ERROR, "Unexpected error, please try again.");
        return handleExceptionInternal(
                ex, problem, new HttpHeaders(), HttpStatus.INTERNAL_SERVER_ERROR, request);
    }

    /** Body {@code @Valid} sai: liệt kê từng field. */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {
        ProblemDetail problem =
                ProblemDetail.forStatusAndDetail(status, "Request has invalid fields.");
        List<Map<String, String>> errors =
                ex.getBindingResult().getFieldErrors().stream()
                        .map(e -> fieldError(e.getField(), e.getDefaultMessage()))
                        .toList();
        problem.setProperty("errors", errors);
        return handleExceptionInternal(ex, problem, headers, status, request);
    }

    /**
     * Tham số {@code @RequestParam}/{@code @PathVariable} vi phạm ràng buộc (ví dụ {@code @Max}).
     */
    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(
            HandlerMethodValidationException ex,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {
        ProblemDetail problem =
                ProblemDetail.forStatusAndDetail(status, "Request has invalid parameters.");
        List<Map<String, String>> errors = new ArrayList<>();
        for (ParameterValidationResult result : ex.getParameterValidationResults()) {
            String field = result.getMethodParameter().getParameterName();
            result.getResolvableErrors()
                    .forEach(e -> errors.add(fieldError(field, e.getDefaultMessage())));
        }
        problem.setProperty("errors", errors);
        return handleExceptionInternal(ex, problem, headers, status, request);
    }

    /** Điểm chung mọi lỗi đi qua (body đã được tạo): bổ sung các trường docs/06 §3 còn thiếu. */
    @Override
    protected ResponseEntity<Object> createResponseEntity(
            Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        if (body instanceof ProblemDetail problem) {
            complete(problem, status, request);
        }
        return super.createResponseEntity(body, headers, status, request);
    }

    private static void complete(ProblemDetail problem, HttpStatusCode status, WebRequest request) {
        Map<String, Object> properties = problem.getProperties();
        String code =
                properties != null && properties.get("code") instanceof String existing
                        ? existing
                        : CODE_BY_STATUS.getOrDefault(status.value(), "ERROR");
        problem.setProperty("code", code);
        problem.setType(URI.create(TYPE_PREFIX + code.toLowerCase(Locale.ROOT).replace('_', '-')));
        problem.setTitle(titleOf(code));
        if (request instanceof ServletWebRequest servlet) {
            problem.setInstance(URI.create(servlet.getRequest().getRequestURI()));
        }
        String requestId = MDC.get(RequestIdFilter.MDC_KEY);
        if (requestId != null) {
            problem.setProperty("requestId", requestId);
        }
    }

    private static Map<String, String> fieldError(String field, String message) {
        return Map.of("field", String.valueOf(field), "message", String.valueOf(message));
    }

    /** {@code INSUFFICIENT_STOCK} → {@code Insufficient stock}. */
    static String titleOf(String code) {
        String words = code.toLowerCase(Locale.ROOT).replace('_', ' ');
        return Character.toUpperCase(words.charAt(0)) + words.substring(1);
    }
}
