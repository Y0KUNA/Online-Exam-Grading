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
public class HttpExamGradingClient implements ExamGradingClient {
    private final RestTemplate http;
    private final String baseUrl;
    private final String secret;

    public HttpExamGradingClient(RestTemplate http, @Value("${app.services.exam-grading-url}") String baseUrl,
            @Value("${app.internal.hmac-secret}") String secret) {
        this.http = http; this.baseUrl = baseUrl; this.secret = secret;
    }

    @Override
    public Map<String, Object> exam(UUID examId) {
        return get("/internal/v1/grading/exams/" + examId + "/summary");
    }

    @Override
    @SuppressWarnings("unchecked")
    public Map<String, Object> snapshot(UUID submissionId) {
        return get("/internal/v1/grading/submissions/" + submissionId + "/snapshot");
    }

    @Override
    public Map<String, Object> councilContext(UUID submissionId) {
        return get("/internal/v1/grading/submissions/" + submissionId + "/council-context");
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> get(String path) {
        Instant now = Instant.now(); UUID requestId = UUID.randomUUID(); String caller = "result-review-service";
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Service-Caller", caller); headers.set("X-Service-Request-Id", requestId.toString());
        headers.set("X-Service-Timestamp", now.toString());
        headers.set("X-Service-Signature", HmacSigner.sign(secret, caller + "\n" + requestId + "\n" + now.toEpochMilli()));
        return http.exchange(baseUrl + path, HttpMethod.GET, new HttpEntity<>(headers), Map.class).getBody();
    }
}
