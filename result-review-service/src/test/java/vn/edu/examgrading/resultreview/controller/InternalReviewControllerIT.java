package vn.edu.examgrading.resultreview.controller;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.mockito.Mockito;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.web.server.ResponseStatusException;
import vn.edu.examgrading.resultreview.client.ExamGradingClient;
import vn.edu.examgrading.resultreview.client.PurgeClient;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Integration test for {@link InternalReviewController#attemptConfirmed} (§9.1
 * evaluation + T26) against the compose PostgreSQL {@code result_review_it}
 * database — Flyway rebuilds the schema every run. {@link ExamGradingClient} and
 * {@link PurgeClient} are mocked: the snapshot endpoint is covered by
 * {@code InternalGradingControllerIT} (exam-grading) and the status endpoint by
 * submission-service tests.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@SuppressWarnings("null")
class InternalReviewControllerIT {

    private JdbcTemplate jdbc;
    private ExamGradingClient examGrading;
    private PurgeClient submissionClient;
    private InternalReviewController controller;
    private final UUID examId = UUID.randomUUID();

    private static String dbPassword() {
        String pw = System.getenv("POSTGRES_PASSWORD");
        if (pw != null && !pw.isBlank()) return pw;
        try {
            Path env = Path.of("..").resolve(".env");
            if (Files.exists(env)) {
                for (String line : Files.readAllLines(env)) {
                    if (line.startsWith("POSTGRES_PASSWORD=")) {
                        return line.substring(line.indexOf('=') + 1).trim();
                    }
                }
            }
        } catch (Exception ignored) { }
        return "change-me";
    }

    @BeforeAll
    void migrate() {
        String url = System.getenv().getOrDefault("IT_DB_URL",
            "jdbc:postgresql://localhost:5435/result_review_it");
        String user = System.getenv().getOrDefault("IT_DB_USER", "exam_grading");
        String password = System.getenv().getOrDefault("IT_DB_PASSWORD", dbPassword());

        DriverManagerDataSource admin = new DriverManagerDataSource();
        admin.setDriverClassName("org.postgresql.Driver");
        admin.setUrl(url);
        admin.setUsername(user);
        admin.setPassword(password);
        JdbcTemplate reset = new JdbcTemplate(admin);
        reset.update("drop schema public cascade");
        reset.update("create schema public");

        Flyway.configure()
            .dataSource(url, user, password)
            .locations("classpath:db/migration")
            .load()
            .migrate();

        DriverManagerDataSource ds = new DriverManagerDataSource();
        ds.setDriverClassName("org.postgresql.Driver");
        ds.setUrl(url);
        ds.setUsername(user);
        ds.setPassword(password);
        jdbc = new JdbcTemplate(ds);
        examGrading = mock(ExamGradingClient.class);
        submissionClient = mock(PurgeClient.class);
        controller = new InternalReviewController(jdbc, examGrading, submissionClient);
    }

    @BeforeEach
    void clean() {
        Mockito.reset(examGrading, submissionClient);
        jdbc.update("delete from council_decision where review_id in (select review_id from review where exam_id=?)", examId);
        jdbc.update("delete from review_note where review_id in (select review_id from review where exam_id=?)", examId);
        jdbc.update("delete from review where exam_id=?", examId);
    }

    private Map<String, Object> attempt(UUID id, boolean regrade, String status, String total) {
        Map<String, Object> m = new java.util.HashMap<>();
        m.put("attemptId", id.toString());
        m.put("graderId", UUID.randomUUID().toString());
        m.put("isRegrade", regrade);
        m.put("status", status);
        if (total != null) m.put("totalScore", total);
        return m;
    }

    private void stubSnapshot(List<Map<String, Object>> attempts, boolean cross, int graderCount, String threshold) {
        when(examGrading.gradingSnapshot(any())).thenReturn(Map.of(
            "examId", examId, "crossGradingEnabled", cross,
            "graderCount", graderCount, "threshold", threshold, "attempts", attempts));
    }

    @Test
    void attemptConfirmed_allWithinThreshold_completesSubmission_t13() {
        UUID submissionId = UUID.randomUUID();
        stubSnapshot(List.of(
            attempt(UUID.randomUUID(), false, "CONFIRMED", "8.0"),
            attempt(UUID.randomUUID(), false, "CONFIRMED", "8.4")), true, 2, "1.0");

        Map<String, Object> res = controller.attemptConfirmed(submissionId, Map.of("attemptId", UUID.randomUUID()));

        assertEquals("COMPLETED", res.get("result"));
        verify(submissionClient).changeStatus(submissionId, "COMPLETED", "GRADING", 100, null);
        assertEquals(0, countReviews(submissionId));
    }

    @Test
    void attemptConfirmed_scoreDifference_opensReviewAndRequiresReview_t14() {
        UUID submissionId = UUID.randomUUID();
        stubSnapshot(List.of(
            attempt(UUID.randomUUID(), false, "CONFIRMED", "9.0"),
            attempt(UUID.randomUUID(), false, "CONFIRMED", "5.0")), true, 2, "1.0");

        Map<String, Object> res = controller.attemptConfirmed(submissionId, Map.of("attemptId", UUID.randomUUID()));

        assertEquals("REVIEW_REQUIRED", res.get("result"));
        assertEquals("SCORE_DIFFERENCE", res.get("reason"));
        verify(submissionClient).changeStatus(submissionId, "REVIEW_REQUIRED", "GRADING", 100, "SCORE_DIFFERENCE");
        assertEquals(1, countReviews(submissionId));
        Map<String, Object> review = jdbc.queryForMap(
            "select reason_type, status, created_by from review where submission_id=?", submissionId);
        assertEquals("SCORE_DIFFERENCE", review.get("reason_type"));
        assertEquals("OPEN", review.get("status"));
        assertEquals("00000000-0000-0000-0000-000000000000", review.get("created_by").toString());
    }

    @Test
    void attemptConfirmed_singleGrading_oneConfirmed_completes() {
        UUID submissionId = UUID.randomUUID();
        stubSnapshot(List.of(attempt(UUID.randomUUID(), false, "CONFIRMED", "7.5")), false, 1, "1.0");

        Map<String, Object> res = controller.attemptConfirmed(submissionId, Map.of("attemptId", UUID.randomUUID()));

        assertEquals("COMPLETED", res.get("result"));
        verify(submissionClient).changeStatus(submissionId, "COMPLETED", "GRADING", 100, null);
    }

    @Test
    void attemptConfirmed_notEnoughConfirmed_waits() {
        UUID submissionId = UUID.randomUUID();
        stubSnapshot(List.of(
            attempt(UUID.randomUUID(), false, "CONFIRMED", "8.0"),
            attempt(UUID.randomUUID(), false, "DRAFT", null)), true, 2, "1.0");

        Map<String, Object> res = controller.attemptConfirmed(submissionId, Map.of("attemptId", UUID.randomUUID()));

        assertEquals("WAITING", res.get("result"));
        assertEquals(1, res.get("confirmed"));
        assertEquals(2, res.get("required"));
        verifyNoInteractions(submissionClient);
    }

    @Test
    void attemptConfirmed_unclosedReview_skipsEvaluation_q05() {
        UUID submissionId = UUID.randomUUID();
        UUID reviewId = UUID.randomUUID();
        jdbc.update("""
            insert into review(review_id,submission_id,exam_id,reason_type,reason,status)
            values(?,?,?,'GRADER_FLAG','flag','OPEN')""", reviewId, submissionId, examId);
        stubSnapshot(List.of(
            attempt(UUID.randomUUID(), false, "CONFIRMED", "9.0"),
            attempt(UUID.randomUUID(), false, "CONFIRMED", "5.0")), true, 2, "1.0");

        Map<String, Object> res = controller.attemptConfirmed(submissionId, Map.of("attemptId", UUID.randomUUID()));

        assertEquals("SKIPPED_OPEN_REVIEW", res.get("result"));
        verifyNoInteractions(submissionClient);
        assertEquals(1, countReviews(submissionId));
    }

    @Test
    void attemptConfirmed_regradeConfirmed_reopensAuthorizedReview_t26() {
        UUID submissionId = UUID.randomUUID();
        UUID reviewId = UUID.randomUUID();
        UUID regradeAttempt = UUID.randomUUID();
        jdbc.update("""
            insert into review(review_id,submission_id,exam_id,reason_type,reason,status,authorized_action)
            values(?,?,?,'GRADER_FLAG','flag','ACTION_AUTHORIZED','REGRADE')""", reviewId, submissionId, examId);
        stubSnapshot(List.of(
            attempt(regradeAttempt, true, "CONFIRMED", "8.0"),
            attempt(UUID.randomUUID(), false, "CONFIRMED", "8.2")), true, 2, "1.0");

        Map<String, Object> res = controller.attemptConfirmed(submissionId, Map.of("attemptId", regradeAttempt.toString()));

        assertEquals("T26", res.get("result"));
        verify(submissionClient).changeStatus(submissionId, "REVIEW_REQUIRED", "GRADING", 100, "REGRADE");
        Map<String, Object> review = jdbc.queryForMap(
            "select status, authorized_action, regrade_attempt_id, version from review where review_id=?", reviewId);
        assertEquals("OPEN", review.get("status"));
        assertNull(review.get("authorized_action"));
        assertEquals(regradeAttempt.toString(), review.get("regrade_attempt_id").toString());
        assertEquals(1, ((Number) review.get("version")).intValue());
    }

    @Test
    void attemptConfirmed_regradeNotConfirmed_keepsAuthorizedReview() {
        UUID submissionId = UUID.randomUUID();
        UUID reviewId = UUID.randomUUID();
        jdbc.update("""
            insert into review(review_id,submission_id,exam_id,reason_type,reason,status,authorized_action)
            values(?,?,?,'GRADER_FLAG','flag','ACTION_AUTHORIZED','REGRADE')""", reviewId, submissionId, examId);
        stubSnapshot(List.of(
            attempt(UUID.randomUUID(), true, "DRAFT", null),
            attempt(UUID.randomUUID(), false, "CONFIRMED", "8.0")), true, 2, "1.0");

        Map<String, Object> res = controller.attemptConfirmed(submissionId, Map.of("attemptId", UUID.randomUUID()));

        // No confirmed regrade → falls through to open-review check → SKIPPED_OPEN_REVIEW
        assertEquals("SKIPPED_OPEN_REVIEW", res.get("result"));
        Map<String, Object> review = jdbc.queryForMap(
            "select status, authorized_action from review where review_id=?", reviewId);
        assertEquals("ACTION_AUTHORIZED", review.get("status"));
        assertEquals("REGRADE", review.get("authorized_action"));
    }

    @Test
    void attemptConfirmed_snapshotUnavailable_502() {
        UUID submissionId = UUID.randomUUID();
        when(examGrading.gradingSnapshot(any())).thenThrow(new RuntimeException("down"));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> controller.attemptConfirmed(submissionId, Map.of("attemptId", UUID.randomUUID())));
        assertEquals(HttpStatus.BAD_GATEWAY, ex.getStatusCode());
        assertEquals("GRADING_SNAPSHOT_UNAVAILABLE", ex.getReason());
    }

    @Test
    void attemptConfirmed_statusSyncFailure_marksPending() {
        UUID submissionId = UUID.randomUUID();
        stubSnapshot(List.of(attempt(UUID.randomUUID(), false, "CONFIRMED", "8.0")), false, 1, "1.0");
        doThrow(new RuntimeException("submission down"))
            .when(submissionClient).changeStatus(any(), any(), any(), anyInt(), any());

        Map<String, Object> res = controller.attemptConfirmed(submissionId, Map.of("attemptId", UUID.randomUUID()));

        assertEquals("COMPLETED", res.get("result"));
        assertEquals("PENDING", res.get("statusSync"));
    }

    @Test
    void attemptConfirmed_sameIdempotencyKey_replaysStoredResponse() {
        UUID submissionId = UUID.randomUUID();
        stubSnapshot(List.of(
            attempt(UUID.randomUUID(), false, "CONFIRMED", "8.0"),
            attempt(UUID.randomUUID(), false, "CONFIRMED", "8.4")), true, 2, "1.0");
        String key = "it-replay-" + UUID.randomUUID();

        Map<String, Object> first = controller.attemptConfirmed(submissionId, Map.of(), key);
        Map<String, Object> second = controller.attemptConfirmed(submissionId, Map.of(), key);

        assertEquals(first, second);
        // Replay must not re-run the evaluation (snapshot fetched once, one status call).
        verify(examGrading, times(1)).gradingSnapshot(any());
        verify(submissionClient, times(1))
            .changeStatus(eq(submissionId), eq("COMPLETED"), eq("GRADING"), eq(100), isNull());
    }

    private int countReviews(UUID submissionId) {
        return jdbc.queryForObject(
            "select count(*) from review where submission_id=?", Integer.class, submissionId);
    }
}
