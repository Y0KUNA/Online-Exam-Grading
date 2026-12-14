package vn.edu.examgrading.examgrading.client;

import java.util.UUID;

/** Service boundary for checking and completing Council-authorized regrades. */
public interface ReviewClient {
    void requireRegradeAuthorization(UUID reviewId, UUID submissionId);
    void regradeConfirmed(UUID reviewId, UUID submissionId, UUID attemptId);
    void attemptConfirmed(UUID submissionId);
    void openGraderFlag(UUID submissionId, UUID examId, UUID graderId, String reason);
}
