package vn.edu.examgrading.common.outbox;

import java.net.URI;
import java.time.Instant;
import java.util.UUID;
import java.util.function.Function;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;
import vn.edu.examgrading.common.security.HmacSigner;

/**
 * Generic §12 route: signed {@code POST} of the stored payload to a URL derived
 * from the event (typically containing {@code aggregateId}). 4xx responses are
 * business rejections (→ DEAD); 5xx/network failures stay retryable.
 */
@SuppressWarnings("null")
public class HttpPostOutboxRoute implements OutboxRoute {

    private final String type;
    private final Function<OutboxEventRecord, String> url;
    private final String secret;
    private final String caller;
    private final RestTemplate http = new RestTemplate();

    public HttpPostOutboxRoute(String type, Function<OutboxEventRecord, String> url,
            String secret, String caller) {
        this.type = type;
        this.url = url;
        this.secret = secret;
        this.caller = caller;
    }

    @Override
    public String type() {
        return type;
    }

    @Override
    public void send(OutboxEventRecord event) {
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
        try {
            http.exchange(URI.create(url.apply(event)), HttpMethod.POST,
                new HttpEntity<>(event.payload(), headers), String.class);
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode().is4xxClientError()) {
                throw OutboxDeliveryException.businessRejected(
                    e.getStatusCode() + " " + e.getResponseBodyAsString());
            }
            throw e;
        }
    }
}
