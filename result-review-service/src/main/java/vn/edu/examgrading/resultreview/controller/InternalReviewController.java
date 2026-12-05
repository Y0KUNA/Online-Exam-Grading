package vn.edu.examgrading.resultreview.controller;

import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import vn.edu.examgrading.resultreview.service.ReviewWorkflowService;

/**
 * Internal endpoints for service-to-service communication (TICKET 02).
 * Not exposed through Gateway - only accessible by other services.
 */
@RestController
@RequestMapping("/internal/v1")
public class InternalReviewController {

    private final JdbcTemplate jdbc;
    private final ReviewWorkflowService workflows;

    public InternalReviewController(JdbcTemplate jdbc, ReviewWorkflowService workflows) {
        this.jdbc = jdbc;
        this.workflows = workflows;
    }

    /** Called after every normal confirmed attempt; opens SCORE_DIFFERENCE when needed. */
    @PostMapping("/reviews/attempt-confirmed")
    public Map<String, Object> attemptConfirmed(@RequestBody Map<String, Object> body) {
        UUID submissionId = UUID.fromString(body.get("submissionId").toString());
        workflows.evaluateAfterAttemptConfirmed(submissionId);
        return Map.of("submissionId", submissionId, "status", "EVALUATED");
    }

    /** Called by Exam & Grading for an issue reported from an assigned paper. */
    @PostMapping("/reviews/grader-flag")
    public Map<String, Object> graderFlag(@RequestBody Map<String, Object> body) {
        return workflows.openGraderFlag(UUID.fromString(body.get("submissionId").toString()),
            UUID.fromString(body.get("examId").toString()), UUID.fromString(body.get("graderId").toString()),
            body.get("reason").toString());
    }

    /**
     * Create review for submission (called by Submission service worker).
     * Request: {submissionId, examId, technicalCode, detail, reason?, createdBy?}
     * technicalCode ∈ TEMPLATE_SIZE_MISMATCH, TEMPLATE_MASK_ERROR, MASK_INSUFFICIENT
     */
    @PostMapping("/reviews")
    public Map<String, Object> createReview(@RequestBody Map<String, Object> body) {
        UUID submissionId = UUID.fromString(body.get("submissionId").toString());
        UUID examId = UUID.fromString(body.get("examId").toString());
        String technicalCode = body.get("technicalCode").toString();
        String detail = body.get("detail") != null ? body.get("detail").toString() : null;
        String reason = body.get("reason") != null ? body.get("reason").toString() : null;
        String createdBy = body.get("createdBy") != null ? body.get("createdBy").toString() : null;

        UUID reviewId = UUID.randomUUID();
        String sql = """
            INSERT INTO review (review_id, submission_id, exam_id, reason_type, technical_code, detail, reason, status, created_by, opened_at)
            VALUES (?, ?, ?, 'ANONYMIZATION', ?, jsonb_build_object('message', ?), ?, 'OPEN', ?, now())
            """;
        jdbc.update(sql, reviewId, submissionId, examId, technicalCode, detail, reason, createdBy);

        return Map.of(
            "reviewId", reviewId,
            "submissionId", submissionId,
            "status", "OPEN"
        );
    }

    /** Called before the Exam Office creates a SINGLE_REVIEW assignment. */
    @PostMapping("/reviews/{reviewId}/regrade-authorization")
    public Map<String, Object> requireRegradeAuthorization(@PathVariable UUID reviewId,
            @RequestBody Map<String, Object> body) {
        UUID submissionId = UUID.fromString(body.get("submissionId").toString());
        int found = jdbc.queryForObject("""
            select count(*) from review
            where review_id=? and submission_id=? and status='ACTION_AUTHORIZED'
              and authorized_action='REGRADE' and reason_type in ('REMARK','GRADER_FLAG')
            """, Integer.class, reviewId, submissionId);
        if (found != 1) throw new IllegalStateException("REVIEW_NOT_AUTHORIZED");
        return Map.of("reviewId", reviewId, "authorizedAction", "REGRADE");
    }

    /** A regrade never overwrites the original attempts: it reopens the review for Council. */
    @PostMapping("/reviews/{reviewId}/regrade-confirmed")
    public Map<String, Object> regradeConfirmed(@PathVariable UUID reviewId,
            @RequestBody Map<String, Object> body) {
        UUID submissionId = UUID.fromString(body.get("submissionId").toString());
        UUID attemptId = UUID.fromString(body.get("attemptId").toString());
        int changed = jdbc.update("""
            update review set status='OPEN', regrade_attempt_id=?, version=version+1
            where review_id=? and submission_id=? and status='ACTION_AUTHORIZED'
              and authorized_action='REGRADE'
            """, attemptId, reviewId, submissionId);
        if (changed != 1) throw new IllegalStateException("REVIEW_NOT_AUTHORIZED");
        return Map.of("reviewId", reviewId, "status", "OPEN", "regradeAttemptId", attemptId);
    }
}
