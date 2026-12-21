package vn.edu.examgrading.resultreview.repository;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Persistence boundary for reviews and review notes. */
@Repository
public class ReviewRepository {
    private final JdbcTemplate jdbc;

    public ReviewRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public List<Map<String, Object>> findUnclosedBySubmission(UUID submissionId) {
        return jdbc.queryForList("""
            select review_id from review
            where submission_id=? and status in ('OPEN','ACTION_AUTHORIZED') limit 1
            """, submissionId);
    }

    public void addNote(UUID noteId, UUID reviewId, UUID authorId, String authorLabel, String text) {
        jdbc.update("""
            insert into review_note(note_id,review_id,author_id,author_label,text,created_at)
            values(?,?,?,?,?,now())
            """, noteId, reviewId, authorId, authorLabel, text);
    }

    public void insertGraderFlag(UUID reviewId, UUID submissionId, UUID examId, String reason, UUID graderId) {
        jdbc.update("""
            insert into review(review_id,submission_id,exam_id,reason_type,reason,status,created_by,opened_at)
            values(?,?,?,'GRADER_FLAG',?,'OPEN',?,now())
            """, reviewId, submissionId, examId, reason, graderId);
    }
}
