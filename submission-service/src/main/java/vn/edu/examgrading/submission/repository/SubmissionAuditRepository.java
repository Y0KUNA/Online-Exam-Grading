package vn.edu.examgrading.submission.repository;

import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Owns append-only audit records for the submission aggregate. */
@Repository
public class SubmissionAuditRepository {
    private final JdbcTemplate jdbc;

    public SubmissionAuditRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public void append(UUID actorId, String action, UUID submissionId, String detailJson) {
        jdbc.update("""
            insert into audit_log(id,actor_id,action,entity_type,entity_id,detail)
            values (?,?,?,'submission',?,?::jsonb)
            """, UUID.randomUUID(), actorId, action, submissionId, detailJson);
    }
}
