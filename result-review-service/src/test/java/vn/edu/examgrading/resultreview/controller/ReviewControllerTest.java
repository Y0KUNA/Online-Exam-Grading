package vn.edu.examgrading.resultreview.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;
import vn.edu.examgrading.common.outbox.JdbcOutboxPublisher;
import vn.edu.examgrading.resultreview.client.ExamGradingClient;
import vn.edu.examgrading.resultreview.client.PurgeClient;

@ExtendWith(MockitoExtension.class)
@SuppressWarnings("null")
class ReviewControllerTest {

    @Mock private JdbcTemplate jdbc;
    @Mock private PurgeClient submissionClient;
    @Mock private ExamGradingClient examGrading;
    @Mock private JdbcOutboxPublisher outbox;
    private ReviewController controller;
    private final UUID reviewId = UUID.randomUUID();
    private final UUID submissionId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        controller = new ReviewController(jdbc, submissionClient, examGrading);
    }

    private void stubReview(String reasonType, String techCode, String status) {
        stubReview(reasonType, techCode, status, null);
    }

    private void stubReview(String reasonType, String techCode, String status, UUID regradeAttemptId) {
        Map<String, Object> row = new HashMap<>();
        row.put("submission_id", submissionId);
        row.put("reason_type", reasonType);
        row.put("technical_code", techCode);
        row.put("status", status);
        row.put("regrade_attempt_id", regradeAttemptId);
        row.put("previous_status", null);
        when(jdbc.queryForList(contains("from review where review_id=?"), eq(reviewId)))
            .thenReturn(List.of(row));
    }

    @Test
    void dismissMaskInsufficient_resolvesAndResumesGrading_t28() {
        stubReview("ANONYMIZATION", "MASK_INSUFFICIENT", "OPEN");
        Map<String, Object> res = controller.decide(reviewId,
            Map.of("decisionType", "DISMISS", "reason", "vùng che đủ dùng"));

        assertEquals("RESOLVED", res.get("status"));
        // T28: submission returns to READY_FOR_GRADING BEFORE the review closes
        verify(submissionClient).resumeGrading(submissionId);
        verify(jdbc).update(contains("resolution_type=?"), eq("DISMISS"), any(), eq(reviewId));
        verify(jdbc, never()).update(contains("authorized_action=?"), any(), any());
    }

    @Test
    void reprocessMaskInsufficient_authorizesAction() {
        stubReview("ANONYMIZATION", "MASK_INSUFFICIENT", "OPEN");
        Map<String, Object> res = controller.decide(reviewId,
            Map.of("decisionType", "REPROCESS", "reason", "che lại"));

        assertEquals("ACTION_AUTHORIZED", res.get("status"));
        verify(submissionClient, never()).resumeGrading(any());
        verify(jdbc).update(contains("authorized_action=?"), eq("REPROCESS"), eq(reviewId));
    }

    @Test
    void decisionNotAllowed_forWrongType() {
        stubReview("ANONYMIZATION", "TEMPLATE_SIZE_MISMATCH", "OPEN");
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> controller.decide(reviewId,
                Map.of("decisionType", "DISMISS", "reason", "x")));
        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, ex.getStatusCode());
        assertEquals("DECISION_NOT_ALLOWED", ex.getReason());
    }

    @Test
    void alreadyDecided() {
        stubReview("ANONYMIZATION", "MASK_INSUFFICIENT", "RESOLVED");
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> controller.decide(reviewId,
                Map.of("decisionType", "DISMISS", "reason", "x")));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("REVIEW_ALREADY_DECIDED", ex.getReason());
    }

    @Test
    void blankReason_422() {
        // reason is validated before any repository lookup
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> controller.decide(reviewId, Map.of("decisionType", "DISMISS", "reason", " ")));
        assertEquals("REASON_REQUIRED", ex.getReason());
    }

    @Test
    void setFinalScore_resolvesWithoutResume() {
        stubReview("SCORE_DIFFERENCE", "", "OPEN");
        Map<String, Object> res = controller.decide(reviewId,
            Map.of("decisionType", "SET_FINAL_SCORE", "reason", "chốt điểm", "finalScore", "8.5"));
        assertEquals("RESOLVED", res.get("status"));
        verify(submissionClient, never()).resumeGrading(any());
    }

    @Test
    void postRegrade_onlySetFinalScoreAllowed_rule4() {
        // §3.2 rule 4 / T16: GRADER_FLAG matrix has no SET_FINAL_SCORE, but after
        // the regrade attempt is confirmed only SET_FINAL_SCORE remains.
        stubReview("GRADER_FLAG", "", "OPEN", UUID.randomUUID());
        Map<String, Object> res = controller.decide(reviewId,
            Map.of("decisionType", "SET_FINAL_SCORE", "reason", "chốt sau chấm lại", "finalScore", "8.0"));
        assertEquals("RESOLVED", res.get("status"));
    }

    @Test
    void postRegrade_otherDecisionRejected() {
        stubReview("GRADER_FLAG", "", "OPEN", UUID.randomUUID());
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> controller.decide(reviewId,
                Map.of("decisionType", "DISMISS", "reason", "x")));
        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, ex.getStatusCode());
        assertEquals("DECISION_NOT_ALLOWED", ex.getReason());
    }

    // ---- T16: SET_FINAL_SCORE → REVIEW_REQUIRED→COMPLETED ----

    @Test
    void setFinalScore_enqueuesReviewResolved_t16() {
        ReviewController withOutbox = new ReviewController(jdbc, submissionClient, examGrading, outbox, 0, true);
        stubReview("SCORE_DIFFERENCE", "", "OPEN");

        ResponseEntity<Map<String, Object>> res = withOutbox.decide(reviewId,
            Map.of("decisionType", "SET_FINAL_SCORE", "reason", "chốt", "finalScore", "8.5"), null);

        assertEquals(HttpStatus.OK, res.getStatusCode());
        assertEquals("RESOLVED", res.getBody().get("status"));
        // T16: outbox submission.status → COMPLETED, expected REVIEW_REQUIRED
        verify(outbox).enqueue(eq(submissionId), eq("submission.status"), eq("submission-service"),
            argThat(p -> p.contains("\"newStatus\":\"COMPLETED\"")
                && p.contains("\"expectedStatus\":\"REVIEW_REQUIRED\"")
                && p.contains("\"reasonCode\":\"REVIEW_RESOLVED\"")),
            eq("review-resolved:" + reviewId));
        verify(submissionClient, never()).changeStatus(any(), any(), any(), anyInt(), any());
        // council_decision ghi decision_source=COUNCIL cho review không phải REMARK
        verify(jdbc).update(contains("decision_source"), any(), eq(reviewId), eq("SET_FINAL_SCORE"),
            any(), eq("chốt"), isNull(), eq("COUNCIL"));
    }

    @Test
    void setFinalScore_remarkReview_marksDecisionSourceRemark() {
        stubReview("REMARK", "", "OPEN");
        controller.decide(reviewId,
            Map.of("decisionType", "SET_FINAL_SCORE", "reason", "chốt", "finalScore", "9.0"));
        verify(jdbc).update(contains("decision_source"), any(), eq(reviewId), eq("SET_FINAL_SCORE"),
            any(), eq("chốt"), isNull(), eq("REMARK"));
    }

    @Test
    void setFinalScore_syncFailure_returns202Pending() {
        // Không có outbox publisher: sync fallback lỗi → quyết định vẫn giữ, 202 PENDING
        doThrow(new RuntimeException("submission down"))
            .when(submissionClient).changeStatus(eq(submissionId), eq("COMPLETED"),
                eq("REVIEW_REQUIRED"), eq(100), eq("REVIEW_RESOLVED"));
        stubReview("SCORE_DIFFERENCE", "", "OPEN");

        ResponseEntity<Map<String, Object>> res = controller.decide(reviewId,
            Map.of("decisionType", "SET_FINAL_SCORE", "reason", "chốt", "finalScore", "8.5"), null);

        assertEquals(HttpStatus.ACCEPTED, res.getStatusCode());
        assertEquals("PENDING", res.getBody().get("statusSync"));
        assertEquals("RESOLVED", res.getBody().get("status"));
        // quyết định vẫn được ghi dù đồng bộ status lỗi
        verify(jdbc).update(contains("insert into council_decision"), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void dismiss_doesNotEmitReviewResolved() {
        stubReview("ANONYMIZATION", "MASK_INSUFFICIENT", "OPEN");
        controller.decide(reviewId, Map.of("decisionType", "DISMISS", "reason", "ok"));
        verify(submissionClient, never()).changeStatus(eq(submissionId), eq("COMPLETED"), any(), anyInt(), any());
    }

    // ---- T23: DISMISS trên review REMARK = bác phúc khảo ----

    private void stubRemarkReview(String previousStatus) {
        Map<String, Object> row = new HashMap<>();
        row.put("submission_id", submissionId);
        row.put("reason_type", "REMARK");
        row.put("technical_code", null);
        row.put("status", "OPEN");
        row.put("regrade_attempt_id", null);
        row.put("previous_status", previousStatus);
        when(jdbc.queryForList(contains("from review where review_id=?"), eq(reviewId)))
            .thenReturn(List.of(row));
    }

    @Test
    void remarkDismiss_t23_returnsPreviousStatusAndReleasesHold() {
        stubRemarkReview("FINALIZED");
        when(submissionClient.submissionDetail(submissionId))
            .thenReturn(Map.of("status", "REVIEW_REQUIRED"));

        Map<String, Object> res = controller.decide(reviewId,
            Map.of("decisionType", "DISMISS", "reason", "bác phúc khảo"));

        assertEquals("RESOLVED", res.get("status"));
        // hủy regrade chưa CONFIRMED trước khi đóng review
        verify(examGrading).discardRegrade(reviewId);
        // gỡ retention_hold khi về FINALIZED
        verify(jdbc).update(contains("retention_hold=false"), eq(submissionId));
        // T23: submission về previous_status
        verify(submissionClient).changeStatus(submissionId, "FINALIZED", "REVIEW_REQUIRED", 100, "REMARK_DISMISSED");
    }

    @Test
    void remarkDismiss_completedPrevious_doesNotTouchHold() {
        stubRemarkReview("COMPLETED");
        when(submissionClient.submissionDetail(submissionId))
            .thenReturn(Map.of("status", "REVIEW_REQUIRED"));

        controller.decide(reviewId, Map.of("decisionType", "DISMISS", "reason", "bác"));

        verify(jdbc, never()).update(contains("retention_hold=false"), eq(submissionId));
        verify(submissionClient).changeStatus(submissionId, "COMPLETED", "REVIEW_REQUIRED", 100, "REMARK_DISMISSED");
    }

    @Test
    void remarkDismiss_gradingDown_502KeepsReviewOpen() {
        stubRemarkReview("FINALIZED");
        when(submissionClient.submissionDetail(submissionId))
            .thenReturn(Map.of("status", "REVIEW_REQUIRED"));
        doThrow(new RuntimeException("grading down")).when(examGrading).discardRegrade(reviewId);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> controller.decide(reviewId, Map.of("decisionType", "DISMISS", "reason", "bác")));

        assertEquals(HttpStatus.BAD_GATEWAY, ex.getStatusCode());
        assertEquals("GRADING_UNAVAILABLE", ex.getReason());
        verify(jdbc, never()).update(contains("insert into council_decision"), any(), any(), any(), any(), any(), any(), any());
    }

    private void stubDetailRow(String reasonType, String status, UUID regradeAttemptId) {
        Map<String, Object> row = new HashMap<>();
        row.put("reviewId", reviewId);
        row.put("submissionId", submissionId);
        row.put("examId", UUID.randomUUID());
        row.put("reasonType", reasonType);
        row.put("technicalCode", "");
        row.put("detail", null);
        row.put("reason", "r");
        row.put("status", status);
        row.put("authorizedAction", null);
        row.put("resolutionType", null);
        row.put("previousStatus", null);
        row.put("regradeAttemptId", regradeAttemptId);
        row.put("openedAt", java.time.OffsetDateTime.now());
        row.put("resolvedAt", null);
        row.put("version", 0);
        when(jdbc.queryForMap(contains("from review where review_id=?"), eq(reviewId)))
            .thenReturn(row);
        when(jdbc.queryForList(contains("from review_note"), eq(reviewId))).thenReturn(List.of());
    }

    @Test
    void detail_returnsFullProjection() {
        stubDetailRow("GRADER_FLAG", "OPEN", null);
        UUID attemptId = UUID.randomUUID();
        when(examGrading.gradingSnapshot(submissionId)).thenReturn(Map.of(
            "examId", UUID.randomUUID(),
            "attempts", List.of(Map.of(
                "attemptId", attemptId.toString(), "label", "GK1", "graderId", UUID.randomUUID().toString(),
                "status", "CONFIRMED", "totalScore", "8.0",
                "questionScores", List.of(Map.of("questionId", "q1", "score", "4.0"))))));
        when(submissionClient.anonymizedFileAccess(submissionId))
            .thenReturn(Map.of("url", "https://files/anonymized.pdf", "expiresAt", "2026-01-01T00:00:00Z"));

        Map<String, Object> res = controller.detail(reviewId);

        assertEquals("GRADER_FLAG", res.get("reasonType"));
        assertEquals(List.of("DISMISS", "REGRADE", "REPLACE_FILE"), res.get("allowedDecisions"));
        assertEquals("https://files/anonymized.pdf", res.get("anonymizedFileAccessUrl"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> attempts = (List<Map<String, Object>>) res.get("attempts");
        assertEquals(1, attempts.size());
        assertEquals("GK1", attempts.get(0).get("label"));
        assertEquals("8.0", attempts.get(0).get("totalScore"));
    }

    @Test
    void detail_postRegrade_allowedDecisionsOnlySetFinalScore() {
        stubDetailRow("GRADER_FLAG", "OPEN", UUID.randomUUID());
        when(examGrading.gradingSnapshot(submissionId)).thenReturn(Map.of("attempts", List.of()));
        when(submissionClient.anonymizedFileAccess(submissionId)).thenReturn(null);

        Map<String, Object> res = controller.detail(reviewId);

        assertEquals(List.of("SET_FINAL_SCORE"), res.get("allowedDecisions"));
        assertNull(res.get("anonymizedFileAccessUrl"));
    }

    @Test
    void detail_resolvedReview_noAllowedDecisions() {
        stubDetailRow("SCORE_DIFFERENCE", "RESOLVED", null);
        when(examGrading.gradingSnapshot(submissionId)).thenReturn(Map.of("attempts", List.of()));
        when(submissionClient.anonymizedFileAccess(submissionId)).thenReturn(null);

        Map<String, Object> res = controller.detail(reviewId);

        assertEquals(List.of(), res.get("allowedDecisions"));
    }

    @Test
    void list_filtersReasonType_andPaginates() {
        when(jdbc.queryForList(contains("reason_type=?"), any(String.class), any(Integer.class))).thenReturn(List.of());

        Map<String, Object> res = controller.list(null, null, "GRADER_FLAG", null, 10);

        assertNotNull(res.get("items"));
        assertNull(res.get("nextCursor"));
    }

    // ---- §9.5 remark ----

    private ReviewController remarkController(int windowDays, boolean allowAfterFinalized) {
        return new ReviewController(jdbc, submissionClient, examGrading, outbox, windowDays, allowAfterFinalized);
    }

    private void stubSubmission(String status) {
        when(submissionClient.submissionDetail(submissionId)).thenReturn(Map.of(
            "submissionId", submissionId, "examId", UUID.randomUUID(), "status", status, "version", 3));
    }

    private void stubNoUnclosedReview() {
        when(jdbc.queryForObject(contains("count(*) from review"), eq(Integer.class), eq(submissionId)))
            .thenReturn(0);
    }

    @Test
    void remark_blankReason_422() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> remarkController(0, true).remark(submissionId, Map.of("reason", " "), null));
        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, ex.getStatusCode());
        assertEquals("REASON_REQUIRED", ex.getReason());
    }

    @Test
    void remark_completed_createsReviewAndEnqueuesStatus() throws Exception {
        ReviewController c = remarkController(0, true);
        stubSubmission("COMPLETED");
        stubNoUnclosedReview();
        when(jdbc.update(contains("insert into review"), any(), any(), any(), any(), any(), nullable(UUID.class)))
            .thenReturn(1);

        var res = c.remark(submissionId, Map.of("reason", "điểm chưa đúng"), null);

        assertEquals(HttpStatus.CREATED, res.getStatusCode());
        assertEquals("OPEN", res.getBody().get("status"));
        verify(outbox).enqueue(eq(submissionId), eq("submission.status"), eq("submission-service"),
            contains("REVIEW_REQUIRED"), startsWith("remark:"));
        verify(jdbc, never()).update(contains("retention_hold"), any(Object.class));
    }

    @Test
    void remark_finalized_setsRetentionHoldInSameFlow() throws Exception {
        ReviewController c = remarkController(0, true);
        stubSubmission("FINALIZED");
        stubNoUnclosedReview();
        UUID resultId = UUID.randomUUID();
        when(jdbc.queryForList(contains("from final_result where submission_id=? and is_current"), eq(submissionId)))
            .thenReturn(List.of(Map.of("result_id", resultId, "purge_status", "PENDING",
                "retention_deadline", Timestamp.from(java.time.Instant.now().plusSeconds(3600)),
                "retention_hold", false)));
        when(jdbc.update(contains("retention_hold=true"), eq(resultId))).thenReturn(1);
        when(jdbc.update(contains("insert into review"), any(), any(), any(), any(), any(), nullable(UUID.class)))
            .thenReturn(1);

        var res = c.remark(submissionId, Map.of("reason", "xin phúc khảo"), null);

        assertEquals(HttpStatus.CREATED, res.getStatusCode());
        verify(jdbc).update(contains("retention_hold=true"), eq(resultId));
        verify(outbox).enqueue(eq(submissionId), eq("submission.status"), eq("submission-service"),
            argThat(p -> p.contains("REVIEW_REQUIRED") && p.contains("FINALIZED")), any());
    }

    @Test
    void remark_finalized_purgedData_409() {
        ReviewController c = remarkController(0, true);
        stubSubmission("FINALIZED");
        stubNoUnclosedReview();
        when(jdbc.queryForList(contains("from final_result where submission_id=? and is_current"), eq(submissionId)))
            .thenReturn(List.of(Map.of("result_id", UUID.randomUUID(), "purge_status", "PURGED",
                "retention_deadline", Timestamp.from(java.time.Instant.now()), "retention_hold", false)));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> c.remark(submissionId, Map.of("reason", "x"), null));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("PURGED_DATA_UNAVAILABLE", ex.getReason());
    }

    @Test
    void remark_finalized_windowClosed_409() {
        ReviewController c = remarkController(0, true);
        stubSubmission("FINALIZED");
        stubNoUnclosedReview();
        when(jdbc.queryForList(contains("from final_result where submission_id=? and is_current"), eq(submissionId)))
            .thenReturn(List.of(Map.of("result_id", UUID.randomUUID(), "purge_status", "PENDING",
                "retention_deadline", Timestamp.from(java.time.Instant.now().minusSeconds(60)),
                "retention_hold", false)));
        when(jdbc.update(contains("retention_hold=true"), any(Object.class))).thenReturn(0);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> c.remark(submissionId, Map.of("reason", "x"), null));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("REMARK_WINDOW_CLOSED", ex.getReason());
    }

    @Test
    void remark_windowDaysExceeded_409() {
        ReviewController c = remarkController(30, true);
        stubSubmission("FINALIZED");
        stubNoUnclosedReview();
        when(jdbc.queryForList(contains("from final_result where submission_id=? and is_current"), eq(submissionId)))
            .thenReturn(List.of(Map.of("result_id", UUID.randomUUID(), "purge_status", "PENDING",
                "retention_deadline", Timestamp.from(java.time.Instant.now().plusSeconds(3600)),
                "retention_hold", false)));
        when(jdbc.queryForList(contains("min(finalized_at)"), eq(submissionId)))
            .thenReturn(List.of(Map.of("first_finalized_at",
                Timestamp.from(java.time.Instant.now().minus(java.time.Duration.ofDays(31))))));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> c.remark(submissionId, Map.of("reason", "x"), null));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("REMARK_WINDOW_CLOSED", ex.getReason());
    }

    @Test
    void remark_allowAfterFinalizedFalse_409() {
        ReviewController c = remarkController(0, false);
        stubSubmission("FINALIZED");
        stubNoUnclosedReview();

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> c.remark(submissionId, Map.of("reason", "x"), null));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("REMARK_WINDOW_CLOSED", ex.getReason());
    }

    @Test
    void remark_unclosedReview_409() {
        ReviewController c = remarkController(0, true);
        stubSubmission("COMPLETED");
        when(jdbc.queryForObject(contains("count(*) from review"), eq(Integer.class), eq(submissionId)))
            .thenReturn(1);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> c.remark(submissionId, Map.of("reason", "x"), null));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("REVIEW_ALREADY_OPEN", ex.getReason());
    }

    @Test
    void remark_invalidStatus_409() {
        ReviewController c = remarkController(0, true);
        stubSubmission("GRADING");

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> c.remark(submissionId, Map.of("reason", "x"), null));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("INVALID_STATE", ex.getReason());
    }

    // ---- §9.5.5/T23 withdraw ----

    private void stubWithdrawableReview(String reasonType, String status, String previousStatus) {
        Map<String, Object> row = new HashMap<>();
        row.put("submission_id", submissionId);
        row.put("reason_type", reasonType);
        row.put("status", status);
        row.put("previous_status", previousStatus);
        when(jdbc.queryForList(contains("from review where review_id=?"), eq(reviewId)))
            .thenReturn(List.of(row));
    }

    @Test
    void withdraw_remarkCompleted_closesAndReturnsToCompleted() throws Exception {
        stubWithdrawableReview("REMARK", "OPEN", "COMPLETED");
        when(submissionClient.submissionDetail(submissionId)).thenReturn(Map.of(
            "submissionId", submissionId, "status", "REVIEW_REQUIRED", "version", 5));
        when(jdbc.update(contains("resolution_type='WITHDRAWN'"), eq(reviewId))).thenReturn(1);

        Map<String, Object> res = controller.withdraw(reviewId);

        assertEquals("RESOLVED", res.get("status"));
        assertEquals("WITHDRAWN", res.get("resolutionType"));
        verify(examGrading).discardRegrade(reviewId);
        verify(jdbc, never()).update(contains("retention_hold=false"), any(Object.class));
        verify(submissionClient).changeStatus(submissionId, "COMPLETED", "REVIEW_REQUIRED", 100, "REMARK_WITHDRAWN");
    }

    @Test
    void withdraw_remarkFinalized_releasesHoldAndReturnsToFinalized() throws Exception {
        stubWithdrawableReview("REMARK", "ACTION_AUTHORIZED", "FINALIZED");
        when(submissionClient.submissionDetail(submissionId)).thenReturn(Map.of(
            "submissionId", submissionId, "status", "GRADING", "version", 6));
        when(jdbc.update(contains("resolution_type='WITHDRAWN'"), eq(reviewId))).thenReturn(1);
        when(jdbc.update(contains("retention_hold=false"), eq(submissionId))).thenReturn(1);

        Map<String, Object> res = controller.withdraw(reviewId);

        assertEquals("RESOLVED", res.get("status"));
        verify(jdbc).update(contains("retention_hold=false"), eq(submissionId));
        verify(submissionClient).changeStatus(submissionId, "FINALIZED", "GRADING", 100, "REMARK_WITHDRAWN");
    }

    @Test
    void withdraw_nonRemarkReview_422() {
        stubWithdrawableReview("GRADER_FLAG", "OPEN", null);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> controller.withdraw(reviewId));
        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, ex.getStatusCode());
        assertEquals("DECISION_NOT_ALLOWED", ex.getReason());
    }

    @Test
    void withdraw_alreadyResolved_409() {
        stubWithdrawableReview("REMARK", "RESOLVED", "COMPLETED");

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> controller.withdraw(reviewId));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("REVIEW_ALREADY_DECIDED", ex.getReason());
    }

    @Test
    void withdraw_reviewNotFound_404() {
        when(jdbc.queryForList(contains("from review where review_id=?"), eq(reviewId)))
            .thenReturn(List.of());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> controller.withdraw(reviewId));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        assertEquals("REVIEW_NOT_FOUND", ex.getReason());
    }

    @Test
    void withdraw_gradingUnavailable_502() {
        stubWithdrawableReview("REMARK", "OPEN", "COMPLETED");
        when(submissionClient.submissionDetail(submissionId)).thenReturn(Map.of(
            "submissionId", submissionId, "status", "REVIEW_REQUIRED"));
        when(examGrading.discardRegrade(reviewId)).thenThrow(new RuntimeException("down"));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> controller.withdraw(reviewId));
        assertEquals(HttpStatus.BAD_GATEWAY, ex.getStatusCode());
        assertEquals("GRADING_UNAVAILABLE", ex.getReason());
    }

    // ---- §9.2/T20 finalize ----

    private void stubFinalizeHappyPath(String status, int confirmedCount) {
        lenient().when(submissionClient.submissionDetail(submissionId)).thenReturn(Map.of(
            "submissionId", submissionId, "examId", UUID.randomUUID(), "status", status));
        lenient().when(jdbc.queryForObject(contains("count(*) from review"), eq(Integer.class), eq(submissionId)))
            .thenReturn(0);
        UUID examId = UUID.randomUUID();
        List<Map<String, Object>> attempts = new java.util.ArrayList<>();
        for (int i = 0; i < confirmedCount; i++) {
            attempts.add(Map.of("attemptId", UUID.randomUUID(), "status", "CONFIRMED",
                "isRegrade", false, "totalScore", "8.0"));
        }
        lenient().when(examGrading.gradingSnapshot(submissionId)).thenReturn(Map.of(
            "examId", examId, "crossGradingEnabled", false, "attempts", attempts));
        // Late-stage stubs are lenient: negative tests bail out before reaching them.
        lenient().when(examGrading.examScale(any())).thenReturn(Map.of("examId", examId, "scale", "10"));
        lenient().when(examGrading.examCore(any())).thenReturn(Map.of("examId", examId, "name", "Giữa kỳ", "subject", "Toán"));
        lenient().when(submissionClient.submissionIdentity(submissionId)).thenReturn(Map.of(
            "candidateId", UUID.randomUUID(), "candidateNumber", "TS001",
            "fullName", "Nguyen Van A", "pseudonym", "PHACH01"));
        lenient().when(jdbc.queryForList(contains("council_decision"), eq(submissionId))).thenReturn(List.of());
        lenient().when(jdbc.queryForList(contains("is_current"), eq(submissionId))).thenReturn(List.of());
    }

    @Test
    void finalize_missingConfirm_422() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> controller.finalize(submissionId, Map.of()));
        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, ex.getStatusCode());
        assertEquals("CONFIRM_REQUIRED", ex.getReason());
    }

    @Test
    void finalize_notCompleted_409() {
        stubFinalizeHappyPath("GRADING", 1);
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> controller.finalize(submissionId, Map.of("confirm", true)));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("INVALID_STATE", ex.getReason());
    }

    @Test
    void finalize_alreadyFinalized_returnsExistingResult() {
        UUID resultId = UUID.randomUUID();
        when(submissionClient.submissionDetail(submissionId)).thenReturn(Map.of(
            "submissionId", submissionId, "status", "FINALIZED"));
        when(jdbc.queryForList(contains("is_current"), eq(submissionId))).thenReturn(List.of(
            Map.of("result_id", resultId, "final_score", new BigDecimal("8.0"),
                "decision_source", "SINGLE_GRADER",
                "finalized_at", Timestamp.from(java.time.Instant.parse("2026-01-01T00:00:00Z")),
                "retention_deadline", Timestamp.from(java.time.Instant.parse("2027-01-01T00:00:00Z")),
                "version", 1)));

        var res = controller.finalize(submissionId, Map.of("confirm", true));

        assertEquals(HttpStatus.OK, res.getStatusCode());
        assertEquals(resultId, res.getBody().get("resultId"));
        assertEquals("FINALIZED", res.getBody().get("status"));
        verify(submissionClient, never()).finalizeSubmission(any(), any());
    }

    @Test
    void finalize_openReview_409() {
        stubFinalizeHappyPath("COMPLETED", 1);
        when(jdbc.queryForObject(contains("count(*) from review"), eq(Integer.class), eq(submissionId)))
            .thenReturn(1);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> controller.finalize(submissionId, Map.of("confirm", true)));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("OPEN_REVIEW", ex.getReason());
    }

    @Test
    void finalize_insufficientGrading_409() {
        stubFinalizeHappyPath("COMPLETED", 0);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> controller.finalize(submissionId, Map.of("confirm", true)));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("INSUFFICIENT_GRADING", ex.getReason());
    }

    @Test
    void finalize_singleGrader_insertsV1AndSyncs() {
        stubFinalizeHappyPath("COMPLETED", 1);

        var res = controller.finalize(submissionId, Map.of("confirm", true));

        assertEquals(HttpStatus.OK, res.getStatusCode());
        assertEquals("SINGLE_GRADER", res.getBody().get("decisionSource"));
        assertEquals("FINALIZED", res.getBody().get("status"));
        assertNotNull(res.getBody().get("resultId"));
        verify(jdbc).update(contains("insert into final_result"), any(), any(), any(), any(),
            any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(submissionClient).finalizeSubmission(eq(submissionId), any());
    }

    @Test
    void finalize_councilScore_winsOverAttempts() {
        stubFinalizeHappyPath("COMPLETED", 2);
        when(jdbc.queryForList(contains("council_decision"), eq(submissionId))).thenReturn(List.of(
            Map.of("final_score", new BigDecimal("9.5"), "reason_type", "REMARK")));

        var res = controller.finalize(submissionId, Map.of("confirm", true));

        assertEquals("REMARK", res.getBody().get("decisionSource"));
        assertEquals(new BigDecimal("9.5"), res.getBody().get("finalScore"));
    }

    @Test
    void finalize_refinalize_supersedesAndCopiesDeadline() {
        stubFinalizeHappyPath("COMPLETED", 1);
        UUID oldResultId = UUID.randomUUID();
        java.time.Instant oldDeadline = java.time.Instant.parse("2027-06-01T00:00:00Z");
        when(jdbc.queryForList(contains("is_current"), eq(submissionId))).thenReturn(List.of(
            Map.of("result_id", oldResultId, "final_score", new BigDecimal("7.0"),
                "decision_source", "SINGLE_GRADER",
                "finalized_at", Timestamp.from(java.time.Instant.parse("2026-01-01T00:00:00Z")),
                "retention_deadline", Timestamp.from(oldDeadline), "version", 1)));

        var res = controller.finalize(submissionId, Map.of("confirm", true));

        assertEquals(HttpStatus.OK, res.getStatusCode());
        assertNotEquals(oldResultId, res.getBody().get("resultId"));
        // retention_deadline must equal the v1 deadline — D-15 never recomputes
        assertEquals(java.time.Instant.parse("2027-06-01T00:00:00Z"), res.getBody().get("retentionDeadline"));
        verify(jdbc).update(contains("is_current=false, superseded_at=now()"), eq(oldResultId));
        // re-finalize must NOT pass finalizedAt to the submission endpoint
        verify(submissionClient).finalizeSubmission(eq(submissionId), isNull());
    }

    // ---- public POST /submissions/{id}/reviews (GRADER_FLAG) ----

    private static String fakeJwt(UUID sub) {
        String header = Base64.getUrlEncoder().withoutPadding().encodeToString("{}".getBytes());
        String payload = Base64.getUrlEncoder().withoutPadding()
            .encodeToString(("{\"sub\":\"" + sub + "\"}").getBytes());
        return "Bearer " + header + "." + payload + ".sig";
    }

    private final UUID graderId = UUID.randomUUID();

    private void stubGraderFlagPath(String submissionStatus, boolean assigned, int unclosed) {
        lenient().when(submissionClient.submissionDetail(submissionId)).thenReturn(Map.of(
            "submissionId", submissionId, "examId", UUID.randomUUID(), "status", submissionStatus));
        lenient().when(examGrading.assignmentCheck(submissionId, graderId)).thenReturn(assigned);
        lenient().when(jdbc.queryForList(contains("from review"), eq(submissionId)))
            .thenReturn(unclosed > 0
                ? List.of(Map.of("review_id", reviewId)) : List.of());
        lenient().when(examGrading.gradingSnapshot(submissionId)).thenReturn(Map.of("attempts", List.of()));
    }

    @Test
    void publicReview_remarkRejected_422() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> controller.createReview(submissionId,
                Map.of("reasonType", "REMARK", "reason", "x"), fakeJwt(graderId)));
        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, ex.getStatusCode());
        assertEquals("UNSUPPORTED_REASON_TYPE", ex.getReason());
    }

    @Test
    void publicReview_blankReason_422() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> controller.createReview(submissionId,
                Map.of("reasonType", "GRADER_FLAG", "reason", " "), fakeJwt(graderId)));
        assertEquals("REASON_REQUIRED", ex.getReason());
    }

    @Test
    void publicReview_unassignedGrader_403() {
        stubGraderFlagPath("GRADING", false, 0);
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> controller.createReview(submissionId,
                Map.of("reasonType", "GRADER_FLAG", "reason", "sai chỗ"), fakeJwt(graderId)));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        assertEquals("RESOURCE_FORBIDDEN", ex.getReason());
    }

    @Test
    void publicReview_unclosedReview_mergesNote() {
        stubGraderFlagPath("REVIEW_REQUIRED", true, 1);
        var res = controller.createReview(submissionId,
            Map.of("reasonType", "GRADER_FLAG", "reason", "bổ sung"), fakeJwt(graderId));

        assertEquals(HttpStatus.OK, res.getStatusCode());
        assertEquals(true, res.getBody().get("merged"));
        assertEquals(reviewId, res.getBody().get("reviewId"));
        verify(jdbc).update(contains("insert into review_note"), any(), eq(reviewId),
            eq(graderId), nullable(String.class), eq("bổ sung"));
        verify(submissionClient, never()).changeStatus(any(), any(), any(), anyInt(), any());
    }

    @Test
    void publicReview_openReview_createsAndEnqueuesT14() throws Exception {
        stubGraderFlagPath("GRADING", true, 0);
        when(jdbc.update(contains("insert into review"), any(), any(), any(), any(), any()))
            .thenReturn(1);

        var res = controller.createReview(submissionId,
            Map.of("reasonType", "GRADER_FLAG", "reason", "điểm câu 3 đáng ngờ"), fakeJwt(graderId));

        assertEquals(HttpStatus.CREATED, res.getStatusCode());
        assertEquals("OPEN", res.getBody().get("status"));
        verify(submissionClient).changeStatus(submissionId, "REVIEW_REQUIRED", "GRADING", 100, "GRADER_FLAG");
    }

    @Test
    void publicReview_notGrading_409() {
        stubGraderFlagPath("COMPLETED", true, 0);
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> controller.createReview(submissionId,
                Map.of("reasonType", "GRADER_FLAG", "reason", "x"), fakeJwt(graderId)));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("INVALID_STATE", ex.getReason());
    }

    // ---- GET /exams/{id}/results join ----

    @Test
    void results_joinsSnapshotPseudonymAndReviewStatus() {
        UUID examId = UUID.randomUUID();
        UUID sid1 = UUID.randomUUID();
        UUID sid2 = UUID.randomUUID();
        java.time.OffsetDateTime now = java.time.OffsetDateTime.now();
        Map<String, Object> row1 = new HashMap<>();
        row1.put("resultId", UUID.randomUUID()); row1.put("submissionId", sid1); row1.put("examId", examId);
        row1.put("candidateId", UUID.randomUUID()); row1.put("candidateNumber", "TS001");
        row1.put("candidateName", "Nguyen Van A"); row1.put("className", "6A");
        row1.put("examName", "Giữa kỳ"); row1.put("subject", "Toán");
        row1.put("finalScore", new BigDecimal("8.0")); row1.put("decisionSource", "SINGLE_GRADER");
        row1.put("finalizedAt", now); row1.put("retentionDeadline", now.plusYears(1));
        row1.put("purgeStatus", "PENDING"); row1.put("version", 1);
        Map<String, Object> row2 = new HashMap<>();
        row2.put("resultId", UUID.randomUUID()); row2.put("submissionId", sid2); row2.put("examId", examId);
        row2.put("candidateId", null); row2.put("candidateNumber", null); row2.put("candidateName", null);
        row2.put("className", null); row2.put("examName", "Giữa kỳ"); row2.put("subject", "Toán");
        row2.put("finalScore", new BigDecimal("7.5")); row2.put("decisionSource", "CROSS_GRADING");
        row2.put("finalizedAt", now); row2.put("retentionDeadline", now.plusYears(1));
        row2.put("purgeStatus", "PURGED"); row2.put("version", 1);
        when(jdbc.queryForList(contains("from final_result where exam_id=? and is_current"), eq(examId)))
            .thenReturn(new java.util.ArrayList<>(List.of(row1, row2)));
        when(submissionClient.pseudonymLookup(any())).thenReturn(Map.of(sid1, "PHACH01"));
        when(jdbc.queryForList(contains("select distinct submission_id from review"), any(Object[].class)))
            .thenReturn(List.of(Map.of("submission_id", sid1)));

        Map<String, Object> res = controller.results(examId);

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) res.get("items");
        assertEquals(2, items.size());
        // sid1: chưa purge → có phách + đang phúc khảo → REVIEW_REQUIRED
        assertEquals("PHACH01", items.get(0).get("pseudonym"));
        assertEquals("REVIEW_REQUIRED", items.get(0).get("reviewStatus"));
        assertEquals("TS001", items.get(0).get("candidateNumber"));
        // sid2: đã purge → không tra cứu phách, snapshot lõi vẫn còn
        assertNull(items.get(1).get("pseudonym"));
        assertEquals("FINALIZED", items.get(1).get("reviewStatus"));
        assertEquals("CROSS_GRADING", items.get(1).get("decisionSource"));
    }
}
