package vn.edu.examgrading.resultreview.controller;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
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
import static org.mockito.Mockito.*;

/**
 * R04 task 8 — integration tests for the remark/withdraw/finalize saga
 * (§9.2/§9.5, T16/T20/T21/T22/T23) against {@code result_review_it}.
 * Service clients are mocked; assertions cover real DB state transitions,
 * retention_hold lifecycle and the sync-fallback status/finalize calls.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@SuppressWarnings("null")
class ReviewFlowIT {

    private JdbcTemplate jdbc;
    private ExamGradingClient examGrading;
    private PurgeClient submissionClient;
    private ReviewController controller;
    private ReviewController windowedController;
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
        controller = new ReviewController(jdbc, submissionClient, examGrading);
        windowedController = new ReviewController(jdbc, submissionClient, examGrading, null, 30, true);
    }

    @BeforeEach
    void clean() {
        Mockito.reset(examGrading, submissionClient);
        jdbc.update("delete from council_decision where review_id in (select review_id from review where exam_id=?)", examId);
        jdbc.update("delete from review_note where review_id in (select review_id from review where exam_id=?)", examId);
        jdbc.update("delete from review where exam_id=?", examId);
        jdbc.update("delete from final_result where exam_id=?", examId);
    }

    // ---------- helpers ----------

    private void stubDetail(UUID submissionId, String status) {
        when(submissionClient.submissionDetail(submissionId)).thenReturn(Map.of(
            "submissionId", submissionId, "examId", examId, "status", status));
    }

    private UUID insertReview(UUID submissionId, String reasonType, String status, String previousStatus) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
            insert into review(review_id,submission_id,exam_id,reason_type,reason,status,previous_status,opened_at)
            values(?,?,?,?,?,?,?, now())""",
            id, submissionId, examId, reasonType, "it", status, previousStatus);
        return id;
    }

    private UUID insertFinalResult(UUID submissionId, String purgeStatus,
            Instant finalizedAt, Instant deadline, boolean hold) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
            insert into final_result(result_id,submission_id,exam_id,final_score,decision_source,
                version,is_current,finalized_at,retention_deadline,retention_hold,retention_hold_at,purge_status)
            values(?,?,?,8.5,'SINGLE_GRADER',1,true,?,?,?,?,?)""",
            id, submissionId, examId, Timestamp.from(finalizedAt), Timestamp.from(deadline),
            hold, hold ? Timestamp.from(Instant.now()) : null, purgeStatus);
        return id;
    }

    private void stubFinalizeHappyPath(UUID submissionId) {
        stubDetail(submissionId, "COMPLETED");
        when(examGrading.gradingSnapshot(submissionId)).thenReturn(Map.of(
            "examId", examId, "crossGradingEnabled", false,
            "attempts", List.of(Map.of(
                "attemptId", UUID.randomUUID().toString(), "status", "CONFIRMED",
                "isRegrade", false, "totalScore", "8.0"))));
        when(examGrading.examScale(examId)).thenReturn(Map.of("scale", "10"));
        when(submissionClient.submissionIdentity(submissionId)).thenReturn(Map.of(
            "candidateId", UUID.randomUUID(), "candidateNumber", "TS01",
            "fullName", "Nguyen Van A", "className", "6A"));
        when(examGrading.examCore(examId)).thenReturn(Map.of("name", "Giua ky Toan", "subject", "Toan"));
    }

    // ---------- remark (§9.5, T21/T22) ----------

    @Test
    void remark_completed_opensReviewAndSyncsReviewRequired() {
        UUID submissionId = UUID.randomUUID();
        stubDetail(submissionId, "COMPLETED");

        var res = controller.remark(submissionId, Map.of("reason", "điểm chưa đúng"), null);

        assertEquals(HttpStatus.CREATED, res.getStatusCode());
        Map<String, Object> review = jdbc.queryForMap(
            "select reason_type as \"rt\", status as \"st\", previous_status as \"ps\" from review where submission_id=?",
            submissionId);
        assertEquals("REMARK", review.get("rt"));
        assertEquals("OPEN", review.get("st"));
        assertEquals("COMPLETED", review.get("ps"));
        // không hold cho bài mới COMPLETED
        verify(submissionClient).changeStatus(submissionId, "REVIEW_REQUIRED", "COMPLETED", 100, "REMARK");
    }

    @Test
    void remark_finalized_setsRetentionHold() {
        UUID submissionId = UUID.randomUUID();
        stubDetail(submissionId, "FINALIZED");
        insertFinalResult(submissionId, "PENDING",
            Instant.now().minus(10, ChronoUnit.DAYS), Instant.now().plus(355, ChronoUnit.DAYS), false);

        var res = controller.remark(submissionId, Map.of("reason", "khiếu nại"), null);

        assertEquals(HttpStatus.CREATED, res.getStatusCode());
        Map<String, Object> row = jdbc.queryForMap(
            "select retention_hold as \"h\", retention_hold_at as \"hat\" from final_result where submission_id=? and is_current",
            submissionId);
        assertEquals(true, row.get("h"));
        assertNotNull(row.get("hat"));
        verify(submissionClient).changeStatus(submissionId, "REVIEW_REQUIRED", "FINALIZED", 100, "REMARK");
    }

    @Test
    void remark_finalized_purgedData_409() {
        UUID submissionId = UUID.randomUUID();
        stubDetail(submissionId, "FINALIZED");
        insertFinalResult(submissionId, "PURGED",
            Instant.now().minus(400, ChronoUnit.DAYS), Instant.now().minus(35, ChronoUnit.DAYS), false);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> controller.remark(submissionId, Map.of("reason", "x"), null));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("PURGED_DATA_UNAVAILABLE", ex.getReason());
    }

    @Test
    void remark_finalized_windowExpired_409() {
        UUID submissionId = UUID.randomUUID();
        stubDetail(submissionId, "FINALIZED");
        // finalized 40 ngày trước, window 30 ngày → đóng
        insertFinalResult(submissionId, "PENDING",
            Instant.now().minus(40, ChronoUnit.DAYS), Instant.now().plus(325, ChronoUnit.DAYS), false);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> windowedController.remark(submissionId, Map.of("reason", "x"), null));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("REMARK_WINDOW_CLOSED", ex.getReason());
    }

    @Test
    void remark_unclosedReview_409() {
        UUID submissionId = UUID.randomUUID();
        stubDetail(submissionId, "COMPLETED");
        insertReview(submissionId, "GRADER_FLAG", "OPEN", null);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> controller.remark(submissionId, Map.of("reason", "x"), null));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("REVIEW_ALREADY_OPEN", ex.getReason());
    }

    // ---------- withdraw / DISMISS → T23 ----------

    @Test
    void withdraw_finalized_releasesHoldAndReturnsStatus() {
        UUID submissionId = UUID.randomUUID();
        UUID reviewId = insertReview(submissionId, "REMARK", "OPEN", "FINALIZED");
        insertFinalResult(submissionId, "PENDING",
            Instant.now().minus(5, ChronoUnit.DAYS), Instant.now().plus(360, ChronoUnit.DAYS), true);
        stubDetail(submissionId, "REVIEW_REQUIRED");

        Map<String, Object> res = controller.withdraw(reviewId);

        assertEquals("RESOLVED", res.get("status"));
        Map<String, Object> review = jdbc.queryForMap(
            "select status as \"st\", resolution_type as \"rt\" from review where review_id=?", reviewId);
        assertEquals("RESOLVED", review.get("st"));
        assertEquals("WITHDRAWN", review.get("rt"));
        Map<String, Object> row = jdbc.queryForMap(
            "select retention_hold as \"h\", retention_hold_at as \"hat\", retention_deadline as \"dl\" "
                + "from final_result where submission_id=? and is_current", submissionId);
        assertEquals(false, row.get("h"));
        assertNull(row.get("hat"));
        // D-15: deadline không đổi
        assertNotNull(row.get("dl"));
        verify(examGrading).discardRegrade(reviewId);
        verify(submissionClient).changeStatus(submissionId, "FINALIZED", "REVIEW_REQUIRED", 100, "REMARK_WITHDRAWN");
    }

    @Test
    void remarkDismiss_t23_releasesHoldAndReturnsStatus() {
        UUID submissionId = UUID.randomUUID();
        UUID reviewId = insertReview(submissionId, "REMARK", "OPEN", "FINALIZED");
        insertFinalResult(submissionId, "PENDING",
            Instant.now().minus(5, ChronoUnit.DAYS), Instant.now().plus(360, ChronoUnit.DAYS), true);
        stubDetail(submissionId, "REVIEW_REQUIRED");

        var res = controller.decide(reviewId, Map.of("decisionType", "DISMISS", "reason", "bác"), null);

        assertEquals(HttpStatus.OK, res.getStatusCode());
        Map<String, Object> review = jdbc.queryForMap(
            "select status as \"st\", resolution_type as \"rt\" from review where review_id=?", reviewId);
        assertEquals("RESOLVED", review.get("st"));
        assertEquals("DISMISS", review.get("rt"));
        Map<String, Object> row = jdbc.queryForMap(
            "select retention_hold as \"h\", retention_hold_at as \"hat\" "
                + "from final_result where submission_id=? and is_current", submissionId);
        assertEquals(false, row.get("h"));
        assertNull(row.get("hat"));
        verify(submissionClient).changeStatus(submissionId, "FINALIZED", "REVIEW_REQUIRED", 100, "REMARK_DISMISSED");
    }

    // ---------- finalize (§9.2, T20) ----------

    @Test
    void finalize_firstRun_insertsV1WithIdentitySnapshot() {
        UUID submissionId = UUID.randomUUID();
        stubFinalizeHappyPath(submissionId);

        var res = controller.finalize(submissionId, Map.of("confirm", true));

        assertEquals(HttpStatus.OK, res.getStatusCode());
        Map<String, Object> row = jdbc.queryForMap("""
            select final_score as "score", decision_source as "ds", version as "v",
                   is_current as "cur", candidate_number as "cnum", candidate_name as "cname",
                   class_name as "cls", exam_name as "ename", subject as "subj",
                   retention_deadline as "dl"
            from final_result where submission_id=?""", submissionId);
        assertEquals(0, new java.math.BigDecimal("8.0").compareTo((java.math.BigDecimal) row.get("score")));
        assertEquals("SINGLE_GRADER", row.get("ds"));
        assertEquals(1, ((Number) row.get("v")).intValue());
        assertEquals(true, row.get("cur"));
        assertEquals("TS01", row.get("cnum"));
        assertEquals("Nguyen Van A", row.get("cname"));
        assertEquals("6A", row.get("cls"));
        assertEquals("Giua ky Toan", row.get("ename"));
        assertEquals("Toan", row.get("subj"));
        assertNotNull(row.get("dl"));
        // sync fallback (không có outbox publisher trong IT)
        verify(submissionClient).finalizeSubmission(eq(submissionId), any(Instant.class));
    }

    @Test
    void finalize_refinalize_insertsV2KeepingDeadline() {
        UUID submissionId = UUID.randomUUID();
        stubFinalizeHappyPath(submissionId);
        controller.finalize(submissionId, Map.of("confirm", true));

        // remark cycle resolved → submission COMPLETED trở lại, finalize lần 2
        controller.finalize(submissionId, Map.of("confirm", true));

        List<Map<String, Object>> rows = jdbc.queryForList(
            "select version as \"v\", is_current as \"cur\", superseded_at as \"sup\", "
                + "retention_deadline as \"dl\" from final_result where submission_id=? order by version",
            submissionId);
        assertEquals(2, rows.size());
        assertEquals(1, ((Number) rows.get(0).get("v")).intValue());
        assertEquals(false, rows.get(0).get("cur"));
        assertNotNull(rows.get(0).get("sup"));
        assertEquals(2, ((Number) rows.get(1).get("v")).intValue());
        assertEquals(true, rows.get(1).get("cur"));
        // D-15: deadline của v2 sao chép nguyên v1
        assertEquals(rows.get(0).get("dl"), rows.get(1).get("dl"));
        // finalizeSubmission chỉ gửi finalizedAt lần đầu → lần 2 gọi với null
        verify(submissionClient, times(2)).finalizeSubmission(eq(submissionId), any());
    }

    @Test
    void finalize_openReview_409() {
        UUID submissionId = UUID.randomUUID();
        stubFinalizeHappyPath(submissionId);
        insertReview(submissionId, "REMARK", "OPEN", "COMPLETED");

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> controller.finalize(submissionId, Map.of("confirm", true)));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("OPEN_REVIEW", ex.getReason());
    }

    @Test
    void finalize_alreadyFinalized_idempotentSameResult() {
        UUID submissionId = UUID.randomUUID();
        stubFinalizeHappyPath(submissionId);
        controller.finalize(submissionId, Map.of("confirm", true));

        // submission đã FINALIZED + có current result → 200 cùng resultId
        stubDetail(submissionId, "FINALIZED");
        var res = controller.finalize(submissionId, Map.of("confirm", true));

        assertEquals(HttpStatus.OK, res.getStatusCode());
        assertEquals("FINALIZED", res.getBody().get("status"));
        assertEquals(1, jdbc.queryForObject(
            "select count(*) from final_result where submission_id=?", Integer.class, submissionId));
    }
}
