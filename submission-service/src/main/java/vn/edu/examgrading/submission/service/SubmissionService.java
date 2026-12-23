package vn.edu.examgrading.submission.service;

import java.util.Map;
import java.util.UUID;
import vn.edu.examgrading.submission.dto.CompleteSubmissionResponse;
import vn.edu.examgrading.submission.dto.InitSubmissionRequest;
import vn.edu.examgrading.submission.dto.InitSubmissionResponse;
import vn.edu.examgrading.submission.dto.ReplaceFileRequest;
import vn.edu.examgrading.submission.dto.SubmissionPageResponse;
import vn.edu.examgrading.submission.dto.UpdatePseudonymRequest;

/**
 * Application-service contract for the submission slice. Implementations must
 * not leak persistence/HTTP types.
 */
public interface SubmissionService {

    InitSubmissionResponse init(UUID examId, InitSubmissionRequest request, UUID actorId, String authorization);

    default InitSubmissionResponse init(UUID examId, InitSubmissionRequest request, UUID actorId) {
        return init(examId, request, actorId, null);
    }
    SubmissionPageResponse listForExam(UUID examId, String status, String cursor, Integer limit);
    Map<String, Object> detail(UUID submissionId);
    Map<String, Object> identity(UUID submissionId);
    Map<String, Object> updatePseudonym(UUID submissionId, UpdatePseudonymRequest request, String authorization);
    Map<String, Object> files(UUID submissionId);
    Map<String, Object> fileAccess(UUID submissionId, String type, Integer version);
    CompleteSubmissionResponse complete(UUID submissionId);
    Map<String, Object> replaceFile(UUID submissionId, ReplaceFileRequest request, String authorization);
    Map<String, Object> completeReplacement(UUID submissionId, UUID replacementId);

    /**
     * §4.4: cancel the submission's live PENDING replacement — marks it
     * CANCELLED and deletes the uploaded object if present. 404 when there is
     * no pending request.
     */
    void cancelReplacement(UUID submissionId);

    /**
     * §4.6/T27: EO reopens an anonymization issue on a READY_FOR_GRADING
     * submission — creates Review ANONYMIZATION/MASK_INSUFFICIENT OPEN via
     * Result, then transitions to REVIEW_REQUIRED. Returns
     * {@code {reviewId,status:"OPEN"}} (201). Idempotent replay returns the
     * same unclosed review.
     */
    Map<String, Object> createAnonymizationIssue(UUID submissionId, String reason,
            String authorization, String idempotencyKey);

    /**
     * §4.1 retry (T17/T18/T19): REVIEW_REQUIRED needs an ACTION_AUTHORIZED
     * review matching the step (FORCE_ANONYMIZE→VALIDATE+force, REPROCESS→
     * ANONYMIZE); FAILED retries only retry-exhausted codes with matching step.
     */
    Map<String, Object> retry(UUID submissionId, String step, Boolean force,
            UUID reviewId, UUID templateId, String authorization);
    Map<String, Object> retryValidation(UUID submissionId, boolean forceTemplateSize, boolean recoverStalled);

    default Map<String, Object> retryValidation(UUID submissionId, boolean forceTemplateSize) {
        return retryValidation(submissionId, forceTemplateSize, false);
    }
}
