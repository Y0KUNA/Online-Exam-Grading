package vn.edu.examgrading.examgrading.client;

import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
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

/** Calls Identity {@code POST /internal/v1/pseudonyms/lookup} with a service signature. */
@Component
public class HttpIdentityClient implements IdentityClient {
    private final RestTemplate http = new RestTemplate();
    private final String baseUrl;
    private final String secret;

    public HttpIdentityClient(@Value("${IDENTITY_URL:http://identity-service:8081}") String baseUrl,
            @Value("${app.internal.hmac-secret:replace-with-a-32-byte-minimum-secret}") String secret) {
        this.baseUrl = baseUrl;
        this.secret = secret;
    }

    @Override @SuppressWarnings("unchecked")
    public Map<UUID, String> pseudonyms(Collection<UUID> submissionIds) {
        Map<UUID, String> result = new HashMap<>();
        if (submissionIds == null || submissionIds.isEmpty()) return result;
        Instant now = Instant.now();
        UUID requestId = UUID.randomUUID();
        String caller = "exam-grading-service";
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Service-Caller", caller);
        headers.set("X-Service-Request-Id", requestId.toString());
        headers.set("X-Service-Timestamp", now.toString());
        headers.set("X-Service-Signature", HmacSigner.sign(secret, caller + "\n" + requestId + "\n" + now.toEpochMilli()));
        Map<String, Object> body = http.exchange(baseUrl + "/internal/v1/pseudonyms/lookup", HttpMethod.POST,
            new HttpEntity<>(Map.of("submissionIds", submissionIds), headers), Map.class).getBody();
        Object items = body == null ? null : body.get("items");
        if (items instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof Map<?, ?> map && map.get("submissionId") != null && map.get("pseudonym") != null) {
                    result.put(UUID.fromString(map.get("submissionId").toString()), map.get("pseudonym").toString());
                }
            }
        }
        return result;
    }
}
