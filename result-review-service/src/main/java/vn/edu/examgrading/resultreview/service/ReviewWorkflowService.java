package vn.edu.examgrading.resultreview.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.examgrading.resultreview.client.ExamGradingClient;
import vn.edu.examgrading.resultreview.client.SubmissionReviewClient;

/** Opens the two academic-review paths: a grader flag and a score disagreement. */
@Service
public class ReviewWorkflowService {
    private final JdbcTemplate jdbc;
    private final SubmissionReviewClient submissions;
    private final ExamGradingClient grading;
    public ReviewWorkflowService(JdbcTemplate jdbc, SubmissionReviewClient submissions, ExamGradingClient grading) {
        this.jdbc = jdbc; this.submissions = submissions; this.grading = grading;
    }

    @Transactional
    public Map<String, Object> openGraderFlag(UUID submissionId, UUID examId, UUID graderId, String reason) {
        if (reason == null || reason.isBlank()) throw new IllegalArgumentException("reason is required");
        return open(submissionId, examId, "GRADER_FLAG", reason.trim(), "GRADING", graderId);
    }

    @Transactional
    @SuppressWarnings("unchecked")
    public void evaluateAfterAttemptConfirmed(UUID submissionId) {
        Map<String, Object> snapshot = grading.gradingSnapshot(submissionId);
        if (!Boolean.TRUE.equals(snapshot.get("crossGradingEnabled"))) return;
        List<Map<String, Object>> attempts = (List<Map<String, Object>>) snapshot.getOrDefault("attempts", List.of());
        List<BigDecimal> scores = attempts.stream()
            .filter(a -> !Boolean.TRUE.equals(a.get("isRegrade")) && a.get("totalScore") != null)
            .map(a -> new BigDecimal(a.get("totalScore").toString())).toList();
        int required = ((Number) snapshot.get("graderCount")).intValue();
        if (scores.size() < required) return;
        BigDecimal low = scores.stream().min(BigDecimal::compareTo).orElseThrow();
        BigDecimal high = scores.stream().max(BigDecimal::compareTo).orElseThrow();
        Object configuredThreshold = snapshot.get("threshold");
        if (configuredThreshold == null) configuredThreshold = snapshot.get("differenceThreshold");
        if (configuredThreshold == null) return;
        BigDecimal threshold = new BigDecimal(configuredThreshold.toString());
        if (high.subtract(low).compareTo(threshold) <= 0) return;
        UUID examId = UUID.fromString(snapshot.get("examId").toString());
        open(submissionId, examId, "SCORE_DIFFERENCE",
            "Confirmed scores differ by " + high.subtract(low).stripTrailingZeros().toPlainString()
                + ", above threshold " + threshold.stripTrailingZeros().toPlainString(),
            "COMPLETED", null);
    }

    private Map<String, Object> open(UUID submissionId, UUID examId, String reasonType, String reason,
            String previousStatus, UUID graderId) {
        List<UUID> existing = jdbc.query("select review_id from review where submission_id=? and status in ('OPEN','ACTION_AUTHORIZED')",
            (rs, row) -> rs.getObject(1, UUID.class), submissionId);
        if (!existing.isEmpty()) return Map.of("reviewId", existing.getFirst(), "merged", true);
        UUID reviewId = UUID.randomUUID();
        jdbc.update("""
            insert into review(review_id,submission_id,exam_id,reason_type,reason,status,previous_status,created_by)
            values(?,?,?,?,?,'OPEN',?,?)
            """, reviewId, submissionId, examId, reasonType, reason, previousStatus, graderId);
        submissions.changeStatus(submissionId, "REVIEW_REQUIRED");
        return Map.of("reviewId", reviewId, "merged", false);
    }
}
