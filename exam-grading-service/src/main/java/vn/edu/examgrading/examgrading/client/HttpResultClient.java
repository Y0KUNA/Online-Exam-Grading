package vn.edu.examgrading.examgrading.client;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import vn.edu.examgrading.common.security.HmacSigner;

/** HTTP implementation of {@link ResultClient} against result-review-service. */
@Component
public class HttpResultClient implements ResultClient {
    private final RestTemplate http = new RestTemplate();
    private final String baseUrl;
    private final String secret;

    public HttpResultClient(@Value("${RESULT_REVIEW_URL:http://result-review-service:8084}") String baseUrl,
            @Value("${app.internal.hmac-secret:replace-with-a-32-byte-minimum-secret}") String secret) {
        this.baseUrl = baseUrl;
        this.secret = secret;
    }

    @Override
    public void graderFlag(UUID submissionId, UUID graderId, UUID attemptId, UUID questionId, String reason) {
        Instant now = Instant.now();
        UUID requestId = UUID.randomUUID();
        String caller = "exam-grading-service";
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Service-Caller", caller);
        headers.set("X-Service-Request-Id", requestId.toString());
        headers.set("X-Service-Timestamp", now.toString());
        headers.set("X-Service-Signature", HmacSigner.sign(secret, caller + "\n" + requestId + "\n" + now.toEpochMilli()));
        headers.set("Idempotency-Key", attemptId + ":flag:" + questionId);
        http.exchange(baseUrl + "/internal/v1/submissions/" + submissionId + "/reviews/grader-flag",
            HttpMethod.POST, new HttpEntity<>(Map.of("graderId", graderId, "attemptId", attemptId, "reason", reason), headers),
            Map.class);
    }

    @Override
    public void attemptConfirmed(UUID submissionId, UUID attemptId) {
        Instant now = Instant.now();
        UUID requestId = UUID.randomUUID();
        String caller = "exam-grading-service";
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Service-Caller", caller);
        headers.set("X-Service-Request-Id", requestId.toString());
        headers.set("X-Service-Timestamp", now.toString());
        headers.set("X-Service-Signature", HmacSigner.sign(secret, caller + "\n" + requestId + "\n" + now.toEpochMilli()));
        headers.set("Idempotency-Key", attemptId.toString());
        http.exchange(baseUrl + "/internal/v1/submissions/" + submissionId + "/attempts-confirmed",
            HttpMethod.POST, new HttpEntity<>(Map.of("idempotencyKey", attemptId.toString()), headers), Map.class);
    }

    @Override
    @SuppressWarnings("unchecked")
    public Map<String, Object> reviewState(UUID reviewId) {
        Instant now = Instant.now();
        UUID requestId = UUID.randomUUID();
        String caller = "exam-grading-service";
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Service-Caller", caller);
        headers.set("X-Service-Request-Id", requestId.toString());
        headers.set("X-Service-Timestamp", now.toString());
        headers.set("X-Service-Signature", HmacSigner.sign(secret, caller + "\n" + requestId + "\n" + now.toEpochMilli()));
        return http.exchange(baseUrl + "/internal/v1/reviews/" + reviewId + "/state",
            HttpMethod.GET, new HttpEntity<>(headers), Map.class).getBody();
    }

    @Override
    @SuppressWarnings("unchecked")
    public Map<UUID, java.math.BigDecimal> finalScores(UUID examId) {
        Instant now = Instant.now();
        UUID requestId = UUID.randomUUID();
        String caller = "exam-grading-service";
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Service-Caller", caller);
        headers.set("X-Service-Request-Id", requestId.toString());
        headers.set("X-Service-Timestamp", now.toString());
        headers.set("X-Service-Signature", HmacSigner.sign(secret, caller + "\n" + requestId + "\n" + now.toEpochMilli()));
        Map<String, Object> body = http.exchange(
            baseUrl + "/internal/v1/exams/" + examId + "/final-scores",
            HttpMethod.GET, new HttpEntity<>(headers), Map.class).getBody();
        if (body == null || !(body.get("items") instanceof java.util.List<?> items)) return Map.of();
        Map<UUID, java.math.BigDecimal> result = new java.util.HashMap<>();
        for (Object item : items) {
            if (!(item instanceof Map<?, ?> row) || row.get("submissionId") == null || row.get("finalScore") == null) continue;
            result.put(UUID.fromString(String.valueOf(row.get("submissionId"))),
                new java.math.BigDecimal(String.valueOf(row.get("finalScore"))));
        }
        return result;
    }
}
