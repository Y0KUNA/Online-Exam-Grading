package vn.edu.examgrading.examgrading.client;

import java.util.Map;
import java.util.UUID;

public interface SubmissionClient {
    Map<String, Object> anonymizedAccess(UUID submissionId);

    /** {@code GET /internal/v1/submissions/{id}} — status/version lookup. */
    Map<String, Object> submission(UUID submissionId);

    /**
     * {@code POST /internal/v1/submissions/{id}/status}. Pass
     * {@code expectedStatus} for optimistic transition checks (T15b) and
     * {@code reasonCode} for the audit trail; either may be null.
     */
    Map<String, Object> changeStatus(UUID submissionId, String newStatus,
            String expectedStatus, int progress, String reasonCode);
}
