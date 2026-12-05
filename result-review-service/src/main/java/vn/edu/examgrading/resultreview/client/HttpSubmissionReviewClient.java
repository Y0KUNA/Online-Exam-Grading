package vn.edu.examgrading.resultreview.client;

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
public class HttpSubmissionReviewClient implements SubmissionReviewClient {
    private final RestTemplate http;
    private final String baseUrl;
    private final String secret;

    public HttpSubmissionReviewClient(RestTemplate http,
            @Value("${app.services.submission-url}") String baseUrl,
            @Value("${app.internal.hmac-secret}") String secret) {
        this.http = http;
        this.baseUrl = baseUrl;
        this.secret = secret;
    }

    @Override
    @SuppressWarnings("unchecked")
    public Map<String, Object> submission(UUID submissionId) {
        return http.exchange(baseUrl + "/internal/v1/submissions/" + submissionId, HttpMethod.GET,
            new HttpEntity<>(headers()), Map.class).getBody();
    }

    @Override
    public void changeStatus(UUID submissionId, String status) {
        http.exchange(baseUrl + "/internal/v1/submissions/" + submissionId + "/status", HttpMethod.POST,
            new HttpEntity<>(Map.of("newStatus", status, "progress", 0), headers()), Map.class);
    }

    @Override
    @SuppressWarnings("unchecked")
    public Map<String, Object> finalizeSubmission(UUID submissionId, java.time.OffsetDateTime finalizedAt,
            java.time.OffsetDateTime retentionDeadline) {
        return http.exchange(baseUrl + "/internal/v1/submissions/" + submissionId + "/finalize", HttpMethod.POST,
            new HttpEntity<>(Map.of("finalizedAt", finalizedAt.toInstant().toString(),
                "retentionDeadline", retentionDeadline.toInstant().toString()), headers()), Map.class).getBody();
    }

    private HttpHeaders headers() {
        Instant now = Instant.now();
        UUID requestId = UUID.randomUUID();
        String caller = "result-review-service";
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Service-Caller", caller);
        headers.set("X-Service-Request-Id", requestId.toString());
        headers.set("X-Service-Timestamp", now.toString());
        headers.set("X-Service-Signature", HmacSigner.sign(secret, caller + "\n" + requestId + "\n" + now.toEpochMilli()));
        return headers;
    }
}
