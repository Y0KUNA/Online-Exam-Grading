package vn.edu.examgrading.common.outbox;

import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

/**
 * §12 rule 6: replays a DEAD {@code outbox_event} by resetting it to PENDING
 * (attempts cleared, next attempt immediate). Only DEAD events are replayable —
 * PENDING will be delivered by the relay anyway, SENT is final.
 */
public final class OutboxReplay {

    private OutboxReplay() { }

    public static Map<String, Object> replay(JdbcTemplate jdbc, UUID eventId) {
        var rows = jdbc.queryForList(
            "select status from outbox_event where event_id=?", eventId);
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "OUTBOX_EVENT_NOT_FOUND");
        }
        String status = String.valueOf(rows.get(0).get("status"));
        if (!"DEAD".equals(status)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "OUTBOX_EVENT_NOT_REPLAYABLE");
        }
        jdbc.update("""
            update outbox_event
            set status='PENDING', attempts=0, next_attempt_at=now(), last_error=null
            where event_id=? and status='DEAD'
            """, eventId);
        return Map.of("eventId", eventId, "status", "PENDING");
    }
}
