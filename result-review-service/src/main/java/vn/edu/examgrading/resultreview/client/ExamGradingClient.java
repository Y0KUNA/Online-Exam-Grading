package vn.edu.examgrading.resultreview.client;

import java.util.Map;
import java.util.UUID;

/** Calls exam-grading-service internal endpoints (grading snapshot, §9.1). */
public interface ExamGradingClient {
    /** {@code GET /internal/v1/grading/submissions/{id}/grading-snapshot}. */
    Map<String, Object> gradingSnapshot(UUID submissionId);

    /**
     * {@code GET /internal/v1/grading/submissions/{id}/assignments/check?graderId=}
     * — whether the grader holds a live assignment for the submission.
     */
    boolean assignmentCheck(UUID submissionId, UUID graderId);

    /**
     * {@code POST /internal/v1/grading/reviews/{id}/discard-regrade} — T23:
     * cancel the review's regrade assignments and discard their DRAFT attempts.
     */
    Map<String, Object> discardRegrade(UUID reviewId);

    /** {@code GET /internal/v1/grading/exams/{id}/core} → {@code {examId,name,subject}}. */
    Map<String, Object> examCore(UUID examId);

    /** {@code GET /internal/v1/grading/exams/{id}/scale} → {@code {examId,scale}}. */
    Map<String, Object> examScale(UUID examId);

    /** {@code GET /internal/v1/grading/exams/{id}/questions} → ordered question list (§9.4 export). */
    Map<String, Object> examQuestions(UUID examId);
}
