package vn.edu.examgrading.examgrading.repository;

import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Owns SQL operations used when assigning grading work. */
@Repository
public class JdbcAssignmentRepository {
    private final JdbcTemplate jdbc;

    public JdbcAssignmentRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Map<String, Object> findGradingConfiguration(UUID examId) {
        return jdbc.queryForMap("select cross_grading_enabled as \"crossGradingEnabled\",grader_count as \"graderCount\" from exam where exam_id=?", examId);
    }

    public void insertBulkAssignment(UUID assignmentId, UUID examId, UUID submissionId, UUID graderId) {
        jdbc.update("insert into grading_assignment(assignment_id,exam_id,submission_id,grader_id,status) values(?,?,?,?, 'ASSIGNED')", assignmentId, examId, submissionId, graderId);
    }

    public int insertReviewAssignment(UUID assignmentId, UUID submissionId, UUID graderId, UUID reviewId) {
        return jdbc.update("""
            insert into grading_assignment(assignment_id,exam_id,submission_id,grader_id,review_id,is_regrade,status)
            select ?, exam_id, ?, ?, ?, true, 'ASSIGNED'
            from grading_assignment where submission_id=? limit 1
            """, assignmentId, submissionId, graderId, reviewId, submissionId);
    }
}
