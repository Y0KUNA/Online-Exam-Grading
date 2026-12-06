package vn.edu.examgrading.resultreview.controller;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import vn.edu.examgrading.common.outbox.OutboxReplay;
import vn.edu.examgrading.common.security.HmacSigner;

/**
 * §12 rule 6: replays a DEAD {@code outbox_event}. Service-signature only —
 * the caller must be this service itself ({@code result-review-service}) and the
 * request must pass the HMAC check; not reachable through the Gateway.
 */
@RestController
@RequestMapping("/internal/v1")
public class InternalOutboxController {

    private static final Set<String> REPLAY_CALLERS = Set.of("result-review-service");

    private final JdbcTemplate jdbc;
    private final String secret;

    public InternalOutboxController(JdbcTemplate jdbc,
            @Value("${app.internal.hmac-secret}") String secret) {
        this.jdbc = jdbc;
        this.secret = secret;
    }

    @PostMapping("/outbox/{eventId}/replay")
    public Map<String, Object> replay(@PathVariable UUID eventId,
        @RequestHeader("X-Service-Caller") String caller,
        @RequestHeader("X-Service-Request-Id") UUID requestId,
        @RequestHeader("X-Service-Timestamp") Instant timestamp,
        @RequestHeader("X-Service-Signature") String signature) {
        if (!REPLAY_CALLERS.contains(caller)
                || Duration.between(timestamp, Instant.now()).abs().toSeconds() > 60
                || !HmacSigner.verify(secret, caller + "\n" + requestId + "\n" + timestamp.toEpochMilli(), signature)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "INVALID_SERVICE_SIGNATURE");
        }
        return OutboxReplay.replay(jdbc, eventId);
    }
}
