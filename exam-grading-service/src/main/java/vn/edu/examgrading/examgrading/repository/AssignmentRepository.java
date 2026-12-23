package vn.edu.examgrading.examgrading.repository;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Persistence boundary for grading assignments. */
@Repository
public class AssignmentRepository {
    private final JdbcTemplate jdbc;

    public AssignmentRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public Map<String, Object> findGradingConfiguration(UUID examId) {
        return jdbc.queryForMap("select cross_grading_enabled as \"crossGradingEnabled\",grader_count as \"graderCount\",status from exam where exam_id=?", examId);
    }

    public List<UUID> findRegisteredGraderIds(UUID examId) {
        return jdbc.queryForList("select user_id from exam_grader where exam_id=?", UUID.class, examId);
    }

    public void insertBulkAssignment(UUID assignmentId, UUID examId, UUID submissionId, UUID graderId) {
        jdbc.update("insert into grading_assignment(assignment_id,exam_id,submission_id,grader_id,status) values(?,?,?,?, 'ASSIGNED')", assignmentId, examId, submissionId, graderId);
    }
    public void setVariant(UUID assignmentId, UUID variantId) {
        jdbc.update("update grading_assignment set variant_id=? where assignment_id=?", variantId, assignmentId);
    }

    /**
     * Reuse cancelled initial-grading work for the same paper and grader. The
     * partial unique index intentionally preserves that historical row, so a
     * fresh INSERT would fail when a dismissed review returns the paper to
     * GRADING. Review/regrade assignments are never restored here.
     */
    public UUID restoreCancelledBulkAssignment(UUID examId, UUID submissionId, UUID graderId) {
        List<UUID> restored = jdbc.queryForList("""
            update grading_assignment set status='ASSIGNED', assigned_at=now()
            where exam_id=? and submission_id=? and grader_id=?
              and review_id is null and status='CANCELLED'
            returning assignment_id
            """, UUID.class, examId, submissionId, graderId);
        return restored.isEmpty() ? null : restored.getFirst();
    }

    public int insertReviewAssignment(UUID assignmentId, UUID submissionId, UUID graderId, UUID reviewId) {
        return jdbc.update("""
            insert into grading_assignment(assignment_id,exam_id,submission_id,grader_id,review_id,is_regrade,status)
            select ?, exam_id, ?, ?, ?, true, 'ASSIGNED'
            from grading_assignment where submission_id=? limit 1
            """, assignmentId, submissionId, graderId, reviewId, submissionId);
    }
}
