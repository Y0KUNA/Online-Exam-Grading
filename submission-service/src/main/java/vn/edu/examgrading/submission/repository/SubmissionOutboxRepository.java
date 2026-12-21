package vn.edu.examgrading.submission.repository;

import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Persistence boundary for durable submission-processing messages. */
@Repository
public class SubmissionOutboxRepository {
    private final JdbcTemplate jdbc;

    public SubmissionOutboxRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public void enqueue(UUID eventId, String type, String payload) {
        jdbc.update("INSERT INTO submission_outbox(event_id, message_type, payload) VALUES (?, ?, cast(? as jsonb))",
            eventId, type, payload);
    }

    public List<Event> lockPending(int limit) {
        return jdbc.query("""
            SELECT event_id, message_type, payload::text FROM submission_outbox
            WHERE status = 'PENDING' ORDER BY created_at LIMIT ? FOR UPDATE SKIP LOCKED
            """, (rs, row) -> new Event(rs.getObject(1, UUID.class), rs.getString(2), rs.getString(3)), limit);
    }

    public void markSent(UUID eventId) {
        jdbc.update("UPDATE submission_outbox SET status = 'SENT', sent_at = now(), last_error = NULL WHERE event_id = ?", eventId);
    }

    public void recordFailure(UUID eventId, String detail) {
        jdbc.update("UPDATE submission_outbox SET attempt = attempt + 1, last_error = ? WHERE event_id = ?", detail, eventId);
    }

    public record Event(UUID id, String type, String payload) { }
}
