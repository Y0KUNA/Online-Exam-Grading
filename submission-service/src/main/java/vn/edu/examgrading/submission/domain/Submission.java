package vn.edu.examgrading.submission.domain;

import java.time.Instant;
import java.util.UUID;

/**
 * Read model of the {@code submission} aggregate row (TICKET 00 contract).
 * Carries plain domain types only; the JDBC repository maps to/from this record.
 */
public record Submission(
        UUID submissionId,
        UUID examId,
        UUID templateId,
        SubmissionStatus status,
        int currentFileVersion,
        int progress,
        Instant uploadExpiresAt,
        Long declaredFileSizeBytes,
        Long fileSizeBytes,
        Integer pageCount,
        String objectKey,
        String failureCode,
        int version,
        Instant updatedAt,
        String examVariant) {

    /** Pre-variant constructor kept for callers/tests that do not track mã đề. */
    public Submission(UUID submissionId, UUID examId, UUID templateId, SubmissionStatus status,
            int currentFileVersion, int progress, Instant uploadExpiresAt,
            Long declaredFileSizeBytes, Long fileSizeBytes, Integer pageCount,
            String objectKey, String failureCode, int version, Instant updatedAt) {
        this(submissionId, examId, templateId, status, currentFileVersion, progress,
            uploadExpiresAt, declaredFileSizeBytes, fileSizeBytes, pageCount,
            objectKey, failureCode, version, updatedAt, null);
    }
}
