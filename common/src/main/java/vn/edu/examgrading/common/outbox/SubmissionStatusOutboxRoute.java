package vn.edu.examgrading.common.outbox;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.time.Instant;
import java.util.UUID;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;
import vn.edu.examgrading.common.security.HmacSigner;

/**
 * §12 route for {@code submission.status} events targeting
 * {@code POST /internal/v1/submissions/{id}/status}. On a 409
 * {@code ILLEGAL_TRANSITION} the current submission status is probed: if the
 * submission is already at {@code newStatus} the event counts as delivered
 * (§12 rule 3); otherwise it is a business rejection → DEAD.
 */
@SuppressWarnings("null")
public class SubmissionStatusOutboxRoute implements OutboxRoute {

    public static final String TYPE = "submission.status";
    public static final String TARGET = "submission-service";

    private static final ObjectMapper JSON = new ObjectMapper();

    private final String baseUrl;
    private final String secret;
    private final String caller;
    private final RestTemplate http = new RestTemplate();

    public SubmissionStatusOutboxRoute(String baseUrl, String secret, String caller) {
        this.baseUrl = baseUrl != null && baseUrl.endsWith("/")
            ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.secret = secret;
        this.caller = caller;
    }

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    public void send(OutboxEventRecord event) {
        String url = baseUrl + "/internal/v1/submissions/" + event.aggregateId() + "/status";
        try {
            exchange(HttpMethod.POST, url, event.payload(), event);
        } catch (HttpClientErrorException.Conflict e) {
            if (alreadyAtTarget(event)) {
                return;
            }
            throw OutboxDeliveryException.businessRejected(
                "ILLEGAL_TRANSITION " + e.getResponseBodyAsString());
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode().is4xxClientError()) {
                throw OutboxDeliveryException.businessRejected(
                    e.getStatusCode() + " " + e.getResponseBodyAsString());
            }
            throw e;
        }
    }

    private boolean alreadyAtTarget(OutboxEventRecord event) {
        String newStatus;
        try {
            JsonNode payload = JSON.readTree(event.payload());
            newStatus = payload.path("newStatus").asText(null);
        } catch (Exception e) {
            return false;
        }
        if (newStatus == null || newStatus.isBlank()) return false;
        try {
            ResponseEntity<String> res = exchange(HttpMethod.GET,
                baseUrl + "/internal/v1/submissions/" + event.aggregateId(),
                null, event);
            String body = res.getBody();
            if (body == null) return false;
            JsonNode status = JSON.readTree(body).path("status");
            return newStatus.equals(status.asText(null));
        } catch (Exception e) {
            return false;
        }
    }

    private ResponseEntity<String> exchange(HttpMethod method, String url,
            String body, OutboxEventRecord event) {
        Instant now = Instant.now();
        UUID requestId = UUID.randomUUID();
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Service-Caller", caller);
        headers.set("X-Service-Request-Id", requestId.toString());
        headers.set("X-Service-Timestamp", now.toString());
        headers.set("X-Service-Signature",
            HmacSigner.sign(secret, caller + "\n" + requestId + "\n" + now.toEpochMilli()));
        headers.set("Idempotency-Key", event.idempotencyKey());
        headers.setContentType(MediaType.APPLICATION_JSON);
        return http.exchange(URI.create(url), method,
            new HttpEntity<>(body, headers), String.class);
    }
}
