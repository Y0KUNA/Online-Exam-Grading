package vn.edu.examgrading.common.api;

import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.server.ResponseStatusException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    @ExceptionHandler(BusinessRuleException.class)
    ResponseEntity<ApiError> businessRule(BusinessRuleException ex, WebRequest request) {
        return ResponseEntity.status(ex.status())
                .contentType(MediaType.APPLICATION_JSON)
                .body(new ApiError(ex.code(), BusinessErrorMessages.messageFor(ex.code(), ex.details()),
                        requestId(request), ex.details()));
    }

    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<ApiError> status(ResponseStatusException ex, WebRequest request) {
        String code = ex.getReason() == null ? "REQUEST_FAILED" : ex.getReason();
        return ResponseEntity.status(ex.getStatusCode())
                .contentType(MediaType.APPLICATION_JSON)
                .body(new ApiError(code, BusinessErrorMessages.messageFor(code), requestId(request), Map.of()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<ApiError> invalid(IllegalArgumentException ex, WebRequest request) {
        return ResponseEntity.badRequest()
                .contentType(MediaType.APPLICATION_JSON)
                .body(new ApiError("VALIDATION_ERROR", "Dữ liệu gửi lên không hợp lệ.", requestId(request), Map.of()));
    }
    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiError> unexpected(Exception ex, WebRequest request) {
        // An endpoint may have declared another response media type, notably an
        // SSE endpoint (text/event-stream). Errors are still represented by the
        // API's JSON envelope, so override that preset type before serialization.
        String requestId = requestId(request);
        log.error("Unhandled service exception: requestId={}, type={}, message={}", requestId,
                ex.getClass().getName(), ex.getMessage(), ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .contentType(MediaType.APPLICATION_JSON)
                .body(new ApiError("INTERNAL_ERROR", "Hệ thống gặp sự cố. Vui lòng thử lại sau.", requestId, Map.of()));
    }
    private String requestId(WebRequest request) {
        String value = request.getHeader("X-Request-Id");
        try { return UUID.fromString(value).toString(); } catch (RuntimeException ignored) { return UUID.randomUUID().toString(); }
    }
}
