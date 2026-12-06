package vn.edu.examgrading.resultreview.client;

import java.net.URI;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import vn.edu.examgrading.common.security.ServiceRequestSigner;
import vn.edu.examgrading.common.security.SignedServiceRequest;

/** Signed calls to exam-grading-service internal endpoints. */
@Component
@SuppressWarnings("null")
public class HttpExamGradingClient implements ExamGradingClient {

    private static final String CALLER = "result-review-service";

    private final RestTemplate restTemplate;
    private final String secret;
    private final String baseUrl;

    public HttpExamGradingClient(RestTemplate restTemplate,
            @Value("${app.internal.hmac-secret}") String secret,
            @Value("${app.services.exam-grading-url:http://localhost:8083}") String baseUrl) {
        this.restTemplate = restTemplate;
        this.secret = secret;
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }

    @Override
    public Map<String, Object> gradingSnapshot(UUID submissionId) {
        SignedServiceRequest signed = ServiceRequestSigner.sign(secret, CALLER, UUID.randomUUID(), Instant.now());
        HttpHeaders headers = signedHeaders(signed);
        ResponseEntity<Map<String, Object>> res = restTemplate.exchange(URI.create(
            baseUrl + "/internal/v1/grading/submissions/" + submissionId + "/grading-snapshot"),
            HttpMethod.GET, new HttpEntity<>(headers),
            new ParameterizedTypeReference<Map<String, Object>>() { });
        return res.getBody() == null ? Map.of() : res.getBody();
    }

    @Override
    public boolean assignmentCheck(UUID submissionId, UUID graderId) {
        SignedServiceRequest signed = ServiceRequestSigner.sign(secret, CALLER, UUID.randomUUID(), Instant.now());
        HttpHeaders headers = signedHeaders(signed);
        ResponseEntity<Map<String, Object>> res = restTemplate.exchange(URI.create(
            baseUrl + "/internal/v1/grading/submissions/" + submissionId
                + "/assignments/check?graderId=" + graderId),
            HttpMethod.GET, new HttpEntity<>(headers),
            new ParameterizedTypeReference<Map<String, Object>>() { });
        Map<String, Object> body = res.getBody();
        return body != null && Boolean.TRUE.equals(body.get("assigned"));
    }

    @Override
    public Map<String, Object> discardRegrade(UUID reviewId) {
        SignedServiceRequest signed = ServiceRequestSigner.sign(secret, CALLER, UUID.randomUUID(), Instant.now());
        HttpHeaders headers = signedHeaders(signed);
        ResponseEntity<Map<String, Object>> res = restTemplate.exchange(URI.create(
            baseUrl + "/internal/v1/grading/reviews/" + reviewId + "/discard-regrade"),
            HttpMethod.POST, new HttpEntity<>(headers),
            new ParameterizedTypeReference<Map<String, Object>>() { });
        return res.getBody() == null ? Map.of() : res.getBody();
    }

    @Override
    public Map<String, Object> examCore(UUID examId) {
        SignedServiceRequest signed = ServiceRequestSigner.sign(secret, CALLER, UUID.randomUUID(), Instant.now());
        HttpHeaders headers = signedHeaders(signed);
        ResponseEntity<Map<String, Object>> res = restTemplate.exchange(URI.create(
            baseUrl + "/internal/v1/grading/exams/" + examId + "/core"),
            HttpMethod.GET, new HttpEntity<>(headers),
            new ParameterizedTypeReference<Map<String, Object>>() { });
        return res.getBody() == null ? Map.of() : res.getBody();
    }

    @Override
    public Map<String, Object> examScale(UUID examId) {
        SignedServiceRequest signed = ServiceRequestSigner.sign(secret, CALLER, UUID.randomUUID(), Instant.now());
        HttpHeaders headers = signedHeaders(signed);
        ResponseEntity<Map<String, Object>> res = restTemplate.exchange(URI.create(
            baseUrl + "/internal/v1/grading/exams/" + examId + "/scale"),
            HttpMethod.GET, new HttpEntity<>(headers),
            new ParameterizedTypeReference<Map<String, Object>>() { });
        return res.getBody() == null ? Map.of() : res.getBody();
    }

    @Override
    public Map<String, Object> examQuestions(UUID examId) {
        SignedServiceRequest signed = ServiceRequestSigner.sign(secret, CALLER, UUID.randomUUID(), Instant.now());
        HttpHeaders headers = signedHeaders(signed);
        ResponseEntity<Map<String, Object>> res = restTemplate.exchange(URI.create(
            baseUrl + "/internal/v1/grading/exams/" + examId + "/questions"),
            HttpMethod.GET, new HttpEntity<>(headers),
            new ParameterizedTypeReference<Map<String, Object>>() { });
        return res.getBody() == null ? Map.of() : res.getBody();
    }

    static HttpHeaders signedHeaders(SignedServiceRequest signed) {
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Service-Caller", signed.caller());
        headers.set("X-Service-Request-Id", signed.requestId().toString());
        headers.set("X-Service-Timestamp", signed.timestamp().toString());
        headers.set("X-Service-Signature", signed.signature());
        return headers;
    }
}
