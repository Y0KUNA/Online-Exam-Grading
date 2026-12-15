package vn.edu.examgrading.resultreview.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Persistence boundary for {@code final_result} and its retention lifecycle. */
@Repository
public class FinalResultRepository {
    private final JdbcTemplate jdbc;

    public FinalResultRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public List<PurgeCandidate> findPurgeCandidates(Instant now, int limit) {
        return jdbc.query("""
            SELECT result_id, submission_id FROM final_result
            WHERE is_current = true AND retention_hold = false AND retention_deadline <= ?
              AND purge_status IN ('PENDING', 'FAILED')
            ORDER BY retention_deadline LIMIT ?
            """, this::mapCandidate, toOffset(now), limit);
    }

    public boolean claimForPurge(UUID resultId) {
        return jdbc.update("""
            UPDATE final_result SET purge_status = 'IN_PROGRESS'
            WHERE result_id = ? AND is_current = true AND retention_hold = false
              AND purge_status IN ('PENDING', 'FAILED')
            """, resultId) > 0;
    }

    public void markPurged(UUID resultId) {
        jdbc.update("UPDATE final_result SET purge_status = 'PURGED', submission_id = NULL WHERE result_id = ?", resultId);
    }

    public void markPurgeFailed(UUID resultId) {
        jdbc.update("UPDATE final_result SET purge_status = 'FAILED' WHERE result_id = ? AND purge_status = 'IN_PROGRESS'", resultId);
    }

    private PurgeCandidate mapCandidate(ResultSet rs, int rowNum) throws SQLException {
        return new PurgeCandidate(rs.getObject("result_id", UUID.class), rs.getObject("submission_id", UUID.class));
    }

    private OffsetDateTime toOffset(Instant instant) {
        return instant == null ? null : instant.atOffset(java.time.ZoneOffset.UTC);
    }

    public record PurgeCandidate(UUID resultId, UUID submissionId) { }
}
