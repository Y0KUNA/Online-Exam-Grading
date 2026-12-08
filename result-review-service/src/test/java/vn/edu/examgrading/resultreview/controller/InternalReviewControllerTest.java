package vn.edu.examgrading.resultreview.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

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
import vn.edu.examgrading.resultreview.client.ExamGradingClient;
import vn.edu.examgrading.resultreview.client.PurgeClient;

@ExtendWith(MockitoExtension.class)
@SuppressWarnings("null")
class InternalReviewControllerTest {

    @Mock private JdbcTemplate jdbc;
    @Mock private ExamGradingClient examGrading;
    @Mock private PurgeClient submissionClient;
    private InternalReviewController controller;

    private final UUID submissionId = UUID.randomUUID();
    private final UUID graderId = UUID.randomUUID();
    private final UUID attemptId = UUID.randomUUID();
    private final UUID examId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        controller = new InternalReviewController(jdbc, examGrading, submissionClient);
        lenient().when(jdbc.queryForList(contains("idempotency_record"), any(UUID.class), any(String.class))).thenReturn(List.of());
        lenient().when(examGrading.gradingSnapshot(submissionId)).thenReturn(Map.of(
            "examId", examId,
            "attempts", List.of(Map.of(
                "attemptId", attemptId.toString(), "graderId", graderId.toString(),
                "label", "GK1", "status", "DRAFT"))));
    }

    private Map<String, Object> flagBody() {
        return Map.of("graderId", graderId.toString(), "attemptId", attemptId.toString(),
            "reason", "đề bài mờ ở câu 3");
    }

    @Test
    void graderFlag_noUnclosedReview_createsReviewAndSyncsStatus() {
        when(jdbc.queryForList(contains("from review"), eq(submissionId))).thenReturn(List.of());

        ResponseEntity<Map<String, Object>> res =
            controller.graderFlag(submissionId, flagBody(), attemptId + ":flag:" + UUID.randomUUID());

        assertEquals(HttpStatus.CREATED, res.getStatusCode());
        assertEquals("OPEN", res.getBody().get("status"));
        assertNotNull(res.getBody().get("reviewId"));
        verify(jdbc).update(contains("'GRADER_FLAG'"), any(), eq(submissionId), any(), any(), any(), eq(graderId));
        verify(submissionClient).changeStatus(submissionId, "REVIEW_REQUIRED", "GRADING", 100, "GRADER_FLAG");
        verify(jdbc).update(contains("idempotency_record"), any(), any(), any(), any(), any());
    }

    @Test
    void graderFlag_unclosedReview_mergesNote() {
        UUID existing = UUID.randomUUID();
        when(jdbc.queryForList(contains("from review"), eq(submissionId)))
            .thenReturn(List.of(Map.of("review_id", existing)));

        ResponseEntity<Map<String, Object>> res =
            controller.graderFlag(submissionId, flagBody(), null);

        assertEquals(HttpStatus.OK, res.getStatusCode());
        assertEquals(existing, res.getBody().get("reviewId"));
        assertEquals(true, res.getBody().get("merged"));
        verify(jdbc).update(contains("insert into review_note"), any(), eq(existing), eq(graderId), eq("GK1"), eq("đề bài mờ ở câu 3"));
        verify(jdbc, never()).update(contains("insert into review("), any(), any(), any(), any(), any(), any());
        verify(submissionClient, never()).changeStatus(any(), any(), any(), anyInt(), any());
    }

    @Test
    void graderFlag_idempotentReplay_returnsStoredResponse() {
        UUID reviewId = UUID.randomUUID();
        String storedBody = "{\"reviewId\":\"" + reviewId + "\",\"status\":\"OPEN\"}";
        when(jdbc.queryForList(contains("idempotency_record"), any(UUID.class), any(String.class)))
            .thenReturn(List.of(Map.of("response_code", 201, "response_body", storedBody)));

        ResponseEntity<Map<String, Object>> res =
            controller.graderFlag(submissionId, flagBody(), "attempt:flag:q1");

        assertEquals(HttpStatus.CREATED, res.getStatusCode());
        assertEquals(reviewId.toString(), res.getBody().get("reviewId"));
        verify(examGrading, never()).gradingSnapshot(any());
        verify(jdbc, never()).update(contains("insert into review("), any(), any(), any(), any(), any(), any());
    }

    @Test
    void graderFlag_blankReason_422() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> controller.graderFlag(submissionId,
                Map.of("graderId", graderId.toString(), "attemptId", attemptId.toString(), "reason", " "), null));
        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, ex.getStatusCode());
        assertEquals("REASON_REQUIRED", ex.getReason());
    }

    @Test
    void graderFlag_attemptNotInSnapshot_404() {
        when(examGrading.gradingSnapshot(submissionId)).thenReturn(Map.of(
            "examId", examId, "attempts", List.of()));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> controller.graderFlag(submissionId, flagBody(), null));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        assertEquals("ATTEMPT_NOT_FOUND", ex.getReason());
    }

    @Test
    void graderFlag_snapshotUnavailable_502() {
        when(examGrading.gradingSnapshot(submissionId)).thenThrow(new RuntimeException("down"));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> controller.graderFlag(submissionId, flagBody(), null));
        assertEquals(HttpStatus.BAD_GATEWAY, ex.getStatusCode());
        assertEquals("GRADING_SNAPSHOT_UNAVAILABLE", ex.getReason());
    }

    @Test
    void graderFlag_statusSyncFailure_marksPending() {
        when(jdbc.queryForList(contains("from review"), eq(submissionId))).thenReturn(List.of());
        doThrow(new RuntimeException("submission down"))
            .when(submissionClient).changeStatus(any(), any(), any(), anyInt(), any());

        ResponseEntity<Map<String, Object>> res =
            controller.graderFlag(submissionId, flagBody(), null);

        assertEquals(HttpStatus.CREATED, res.getStatusCode());
        assertEquals("PENDING", res.getBody().get("statusSync"));
    }

    @Test
    void createReview_rejectsNonAnonymizationReasonType() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> controller.createReview(Map.of(
                "submissionId", submissionId.toString(), "examId", examId.toString(),
                "technicalCode", "TEMPLATE_SIZE_MISMATCH", "reasonType", "GRADER_FLAG")));
        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, ex.getStatusCode());
        assertEquals("UNSUPPORTED_REASON_TYPE", ex.getReason());
    }

    @Test
    void createReview_bindsCreatedByAsUuid() {
        UUID actorId = UUID.randomUUID();
        when(jdbc.queryForList(contains("FROM review"), eq(submissionId))).thenReturn(List.of());

        Map<String, Object> result = controller.createReview(Map.of(
            "submissionId", submissionId.toString(), "examId", examId.toString(),
            "technicalCode", "TEMPLATE_SIZE_MISMATCH", "reason", "Template size mismatch",
            "createdBy", actorId.toString()));

        assertEquals("OPEN", result.get("status"));
        verify(jdbc).update(contains("INSERT INTO review"), any(UUID.class), eq(submissionId), eq(examId),
            eq("ANONYMIZATION"), eq("TEMPLATE_SIZE_MISMATCH"), isNull(),
            eq("Template size mismatch"), eq(actorId));
    }

    @Test
    void createReview_rejectsNonUuidCreatedBy() {
        assertThrows(IllegalArgumentException.class, () -> controller.createReview(Map.of(
            "submissionId", submissionId.toString(), "examId", examId.toString(),
            "technicalCode", "TEMPLATE_SIZE_MISMATCH", "reason", "Template size mismatch",
            "createdBy", "VALIDATION_WORKER")));
    }
}
