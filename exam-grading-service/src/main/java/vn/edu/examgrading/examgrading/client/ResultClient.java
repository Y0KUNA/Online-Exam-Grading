package vn.edu.examgrading.examgrading.client;

import java.util.UUID;

/** Calls result-review-service internal endpoints (grader-flag, attempts-confirmed). */
public interface ResultClient {
    /**
     * {@code POST /internal/v1/submissions/{id}/reviews/grader-flag} — creates or
     * merges a GRADER_FLAG review (Q-04/D-21). Idempotent via Idempotency-Key.
     */
    void graderFlag(UUID submissionId, UUID graderId, UUID attemptId, UUID questionId, String reason);

    /**
     * {@code POST /internal/v1/submissions/{id}/attempt-confirmed} — notifies
     * Result that an attempt was confirmed so it can run the §9.1 evaluation
     * (score-difference check, T13/T14). Idempotent by attemptId.
     */
    void attemptConfirmed(UUID submissionId, UUID attemptId);

    /**
     * {@code GET /internal/v1/reviews/{id}/state} — status, authorizedAction and
     * technicalCode of a review. Used to probe ACTION_AUTHORIZED(REGRADE)
     * before creating a SINGLE_REVIEW assignment (R00 task 7).
     */
    java.util.Map<String, Object> reviewState(UUID reviewId);

    /**
     * Current final scores by submission for one exam. This internal projection
     * deliberately excludes candidate identity and any result-export fields.
     */
    default java.util.Map<UUID, java.math.BigDecimal> finalScores(UUID examId) {
        return java.util.Map.of();
    }
}
