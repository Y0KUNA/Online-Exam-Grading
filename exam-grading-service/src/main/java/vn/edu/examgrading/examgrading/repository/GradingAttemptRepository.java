package vn.edu.examgrading.examgrading.repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Persistence boundary for attempts and their per-question scores. */
@Repository
public class GradingAttemptRepository {
    private final JdbcTemplate jdbc;

    public GradingAttemptRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public List<Map<String, Object>> findByAssignment(UUID assignmentId) {
        return jdbc.queryForList("""
            select attempt_id as "attemptId",assignment_id as "assignmentId",status,
                   attempt_no as "attemptNo",is_regrade as "isRegrade",rubric_id as "rubricId"
            from grading_attempt where assignment_id=? order by attempt_no
            """, assignmentId);
    }

    public boolean insertDraft(UUID attemptId, UUID assignmentId) {
        return jdbc.update("""
            insert into grading_attempt(attempt_id,assignment_id,status,attempt_no,is_regrade,rubric_id)
            select ?, a.assignment_id, 'DRAFT',
                   coalesce((select max(t.attempt_no) from grading_attempt t where t.assignment_id = a.assignment_id), 0) + 1,
                   (a.review_id is not null),
                   (select r.rubric_id from rubric r where r.exam_id = a.exam_id and r.status = 'ACTIVE'
                      order by r.version desc limit 1)
            from grading_assignment a where a.assignment_id = ?
            """, attemptId, assignmentId) > 0;
    }

    public void markAssignmentInProgress(UUID assignmentId) {
        jdbc.update("update grading_assignment set status='IN_PROGRESS' where assignment_id=? and status='ASSIGNED'", assignmentId);
    }

    public Map<String, Object> findSummary(UUID attemptId) {
        return jdbc.queryForMap("""
            select attempt_id as "attemptId",assignment_id as "assignmentId",status,
                   attempt_no as "attemptNo",is_regrade as "isRegrade",rubric_id as "rubricId"
            from grading_attempt where attempt_id=?
            """, attemptId);
    }

    public void upsertQuestionScore(UUID attemptId, UUID questionId, BigDecimal score, String note,
            boolean needsReview, String criterionScoresJson) {
        jdbc.update("""
            insert into question_score(attempt_id,question_id,score,note,needs_review,criterion_scores) values(?,?,?,?,?,cast(? as jsonb))
            on conflict(attempt_id,question_id) do update set score=excluded.score,note=excluded.note,needs_review=excluded.needs_review,criterion_scores=excluded.criterion_scores
            """, attemptId, questionId, score, note, needsReview, criterionScoresJson);
    }

    public BigDecimal totalScore(UUID attemptId) {
        return jdbc.queryForObject("select coalesce(sum(score), 0) from question_score where attempt_id=?", BigDecimal.class, attemptId);
    }

    public void updateTotal(UUID attemptId, BigDecimal total) {
        jdbc.update("update grading_attempt set total_score=? where attempt_id=?", total, attemptId);
    }
}
