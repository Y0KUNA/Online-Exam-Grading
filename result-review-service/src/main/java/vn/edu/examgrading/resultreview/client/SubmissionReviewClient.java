package vn.edu.examgrading.resultreview.client;

import java.util.Map;
import java.util.UUID;

/** Minimal Submission boundary used by the remark workflow. */
public interface SubmissionReviewClient {
    Map<String, Object> submission(UUID submissionId);
    void changeStatus(UUID submissionId, String status);
    Map<String, Object> finalizeSubmission(UUID submissionId, java.time.OffsetDateTime finalizedAt,
        java.time.OffsetDateTime retentionDeadline);
}
