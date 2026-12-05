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

@Component
public class HttpReviewClient implements ReviewClient {
    private final RestTemplate http = new RestTemplate();
    private final String baseUrl;
    private final String secret;

    public HttpReviewClient(@Value("${RESULT_REVIEW_URL:http://result-review-service:8084}") String baseUrl,
            @Value("${app.internal.hmac-secret:replace-with-a-32-byte-minimum-secret}") String secret) {
        this.baseUrl = baseUrl;
        this.secret = secret;
    }

    @Override
    public void requireRegradeAuthorization(UUID reviewId, UUID submissionId) {
        exchange("/internal/v1/reviews/" + reviewId + "/regrade-authorization", Map.of("submissionId", submissionId));
    }

    @Override
    public void regradeConfirmed(UUID reviewId, UUID submissionId, UUID attemptId) {
        exchange("/internal/v1/reviews/" + reviewId + "/regrade-confirmed",
            Map.of("submissionId", submissionId, "attemptId", attemptId));
    }

    @Override
    public void attemptConfirmed(UUID submissionId) {
        exchange("/internal/v1/reviews/attempt-confirmed", Map.of("submissionId", submissionId));
    }

    @Override
    public void openGraderFlag(UUID submissionId, UUID examId, UUID graderId, String reason) {
        exchange("/internal/v1/reviews/grader-flag", Map.of(
            "submissionId", submissionId, "examId", examId, "graderId", graderId, "reason", reason));
    }

    private void exchange(String path, Map<String, Object> body) {
        Instant now = Instant.now();
        UUID requestId = UUID.randomUUID();
        String caller = "exam-grading-service";
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Service-Caller", caller);
        headers.set("X-Service-Request-Id", requestId.toString());
        headers.set("X-Service-Timestamp", now.toString());
        headers.set("X-Service-Signature", HmacSigner.sign(secret, caller + "\n" + requestId + "\n" + now.toEpochMilli()));
        http.exchange(baseUrl + path, HttpMethod.POST, new HttpEntity<>(body, headers), Map.class);
    }
}
