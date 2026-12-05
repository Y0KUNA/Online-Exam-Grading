package vn.edu.examgrading.resultreview.client;

import java.time.Instant;
import java.util.List;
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
public class HttpIdentityExportClient implements IdentityExportClient {
    private final RestTemplate http;
    private final String baseUrl;
    private final String secret;

    public HttpIdentityExportClient(RestTemplate http,
            @Value("${app.services.identity-url}") String baseUrl,
            @Value("${app.internal.hmac-secret}") String secret) {
        this.http = http;
        this.baseUrl = baseUrl;
        this.secret = secret;
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> candidatesForExport(UUID examId) {
        Map<String, Object> body = http.exchange(baseUrl + "/internal/v1/exams/" + examId + "/export-candidates",
            HttpMethod.GET, new HttpEntity<>(headers()), Map.class).getBody();
        Object items = body == null ? null : body.get("items");
        return items instanceof List<?> list ? (List<Map<String, Object>>) list : List.of();
    }

    private HttpHeaders headers() {
        Instant now = Instant.now();
        UUID requestId = UUID.randomUUID();
        String caller = "result-review-service";
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Service-Caller", caller);
        headers.set("X-Service-Request-Id", requestId.toString());
        headers.set("X-Service-Timestamp", now.toString());
        headers.set("X-Service-Signature", HmacSigner.sign(secret,
            caller + "\n" + requestId + "\n" + now.toEpochMilli()));
        return headers;
    }
}
