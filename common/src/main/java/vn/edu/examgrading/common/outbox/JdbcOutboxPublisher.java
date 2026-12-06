package vn.edu.examgrading.common.outbox;

import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * §12 transactional outbox writer. {@link #enqueue} inserts a PENDING
 * {@code outbox_event} row through the caller's {@link JdbcTemplate}, so it
 * commits atomically with the business change when called inside the same
 * transaction. {@code idempotencyKey} is unique — a replayed enqueue of the
 * same logical event is a no-op rather than a duplicate delivery.
 */
public class JdbcOutboxPublisher {

    private final JdbcTemplate jdbc;

    public JdbcOutboxPublisher(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * @param payloadJson JSON body sent to the target endpoint (stored as jsonb).
     * @return the new event id, or null when the idempotency key already exists.
     */
    public UUID enqueue(UUID aggregateId, String type, String targetService,
            String payloadJson, String idempotencyKey) {
        UUID eventId = UUID.randomUUID();
        int inserted = jdbc.update("""
            insert into outbox_event(event_id,aggregate_id,type,target_service,payload,
                idempotency_key,status,next_attempt_at,created_at)
            values(?,?,?,?,?::jsonb,?,'PENDING',now(),now())
            on conflict (idempotency_key) do nothing
            """, eventId, aggregateId, type, targetService, payloadJson, idempotencyKey);
        return inserted == 0 ? null : eventId;
    }
}
