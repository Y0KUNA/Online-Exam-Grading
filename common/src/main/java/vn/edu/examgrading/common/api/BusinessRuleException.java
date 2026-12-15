package vn.edu.examgrading.common.api;

import java.util.Map;
import org.springframework.http.HttpStatusCode;

/** A business-rule violation with a stable code and safe response details. */
public final class BusinessRuleException extends RuntimeException {
    private final HttpStatusCode status;
    private final String code;
    private final Map<String, Object> details;

    public BusinessRuleException(HttpStatusCode status, String code, Map<String, Object> details) {
        super(code);
        this.status = status;
        this.code = code;
        this.details = Map.copyOf(details == null ? Map.of() : details);
    }

    public HttpStatusCode status() { return status; }
    public String code() { return code; }
    public Map<String, Object> details() { return details; }
}
