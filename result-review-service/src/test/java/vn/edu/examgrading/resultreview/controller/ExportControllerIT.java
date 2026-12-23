package vn.edu.examgrading.resultreview.controller;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.mockito.Mockito;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import vn.edu.examgrading.resultreview.client.ExamGradingClient;
import vn.edu.examgrading.resultreview.client.PurgeClient;
import vn.edu.examgrading.resultreview.service.ExportService;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * RESULTS_EXPORT_PLAN E04 — integration tests for {@link ExportController}
 * against {@code result_review_it}: full §9.4 columns before purge, core-only
 * after purge, RESULTS_NOT_FINALIZED guard and format validation.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@SuppressWarnings("null")
class ExportControllerIT {

    private JdbcTemplate jdbc;
    private ExamGradingClient examGrading;
    private PurgeClient submissionClient;
    private ExportController controller;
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
        controller = new ExportController(new ExportService(jdbc, submissionClient, examGrading));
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

    private UUID insertResult(UUID submissionId, String purgeStatus) {
        UUID resultId = UUID.randomUUID();
        jdbc.update("""
            insert into final_result(result_id,submission_id,exam_id,candidate_number,candidate_name,
                class_name,exam_name,subject,final_score,decision_source,finalized_at,
                retention_deadline,purge_status,is_current)
            values(?,?,?,?,?,?,?,?,?,?,?::timestamptz,?::timestamptz,?,true)
            """, resultId, submissionId, examId, "001", "Nguyen Van A", "6A1",
            "Giua ky 1", "Toan", new BigDecimal("8.50"), "CROSS",
            Timestamp.from(Instant.now()), Timestamp.from(Instant.now().plusSeconds(86400)), purgeStatus);
        return resultId;
    }

    private void stubAllFinalized(UUID... sids) {
        Map<String, Object> page = Map.of("items", java.util.Arrays.stream(sids)
            .map(s -> Map.<String, Object>of("submissionId", s, "status", "FINALIZED"))
            .toList(), "nextCursor", "");
        when(submissionClient.listSubmissions(isNull(), isNull(), eq(examId), isNull(), eq(500)))
            .thenReturn(page);
    }

    private void stubExamAndSnapshot(UUID q1, UUID q2, UUID sid) {
        when(examGrading.examQuestions(examId)).thenReturn(Map.of("examId", examId, "questions", List.of(
            Map.of("questionId", q1, "orderNo", 1, "itemCode", "C1", "maxScore", new BigDecimal("5")),
            Map.of("questionId", q2, "orderNo", 2, "itemCode", "C2", "maxScore", new BigDecimal("5")))));
        when(examGrading.gradingSnapshot(sid)).thenReturn(Map.of("attempts", List.of(
            Map.of("label", "GK1", "status", "CONFIRMED", "totalScore", new BigDecimal("8.5"),
                "questionScores", List.of(
                    Map.of("questionId", q1, "score", new BigDecimal("4.5"), "note", "on"),
                    Map.of("questionId", q2, "score", new BigDecimal("4"), "note", " ")),
                "isRegrade", false),
            Map.of("label", "GK2", "status", "CONFIRMED", "totalScore", new BigDecimal("7"),
                "questionScores", List.of(), "isRegrade", false))));
        when(submissionClient.pseudonymLookup(anyList())).thenReturn(Map.of(sid, "PSEU-01"));
    }

    private String csv(ResponseEntity<?> res) {
        assertEquals(200, res.getStatusCode().value());
        return new String((byte[]) res.getBody(), StandardCharsets.UTF_8);
    }

    // ---------- tests ----------

    @Test
    void export_csv_beforePurge_hasFullSection9_4Columns() {
        UUID sid = UUID.randomUUID();
        UUID q1 = UUID.randomUUID();
        UUID q2 = UUID.randomUUID();
        insertResult(sid, "PENDING");
        UUID reviewId = UUID.randomUUID();
        jdbc.update("insert into review(review_id,submission_id,exam_id,reason_type,reason,status,opened_at)"
            + " values(?,?,?,'REMARK','check','RESOLVED',now())", reviewId, sid, examId);
        jdbc.update("insert into review_note(note_id,review_id,author_id,author_label,text,created_at)"
            + " values(?,?,?,?,?,now())", UUID.randomUUID(), reviewId, null, null, "sai ten");
        stubAllFinalized(sid);
        stubExamAndSnapshot(q1, q2, sid);

        String body = csv(controller.export(examId, "csv"));

        assertTrue(body.startsWith("\uFEFF"));
        String[] lines = body.split("\r\n");
        String header = lines[0];
        for (String col : List.of("Kỳ thi", "SBD", "Số phách", "GK1_Tổng", "GK1_Câu1", "GK1_Câu2",
                "GK1_Ghi chú", "GK2_Tổng", "Điểm cuối", "Nguồn quyết định", "Trạng thái",
                "Ghi chú vấn đề")) {
            assertTrue(header.contains(col), "missing column " + col);
        }
        String row = lines[1];
        assertTrue(row.contains("Nguyen Van A"));
        assertTrue(row.contains("PSEU-01"));
        assertTrue(row.contains("8.50"));
        assertTrue(row.contains("4.50"));
        assertTrue(row.contains("sai ten"));
        assertTrue(row.contains("CROSS"));
    }

    @Test
    void export_afterPurge_keepsOnlyCoreColumns() {
        UUID resultId = insertResult(null, "PURGED");
        jdbc.update("update final_result set submission_id=null where result_id=?", resultId);
        stubAllFinalized();
        when(examGrading.examQuestions(examId)).thenReturn(Map.of("examId", examId, "questions", List.of()));

        String body = csv(controller.export(examId, "csv"));

        verify(examGrading, never()).gradingSnapshot(any());
        verify(submissionClient, never()).pseudonymLookup(anyList());
        String[] lines = body.split("\r\n");
        assertTrue(lines[1].contains("Nguyen Van A"));
        assertTrue(lines[1].contains("8.50"));
        // Không còn cột GK* lẫn giá trị phách.
        assertFalse(lines[0].contains("GK1_"));
    }

    @Test
    void export_unfinalizedSubmissions_returns409WithCount() {
        UUID sid = UUID.randomUUID();
        insertResult(sid, "PENDING");
        when(submissionClient.listSubmissions(isNull(), isNull(), eq(examId), isNull(), eq(500)))
            .thenReturn(Map.of("items", List.of(
                Map.of("submissionId", sid, "status", "COMPLETED")), "nextCursor", ""));

        ResponseEntity<?> res = controller.export(examId, "csv");

        assertEquals(409, res.getStatusCode().value());
        Map<?, ?> body = (Map<?, ?>) res.getBody();
        assertEquals("RESULTS_NOT_FINALIZED", body.get("code"));
        assertEquals(1, body.get("unfinalizedCount"));
    }

    @Test
    void export_unsupportedFormat_returns422() {
        ResponseEntity<?> res = controller.export(examId, "pdf");
        assertEquals(422, res.getStatusCode().value());
        assertEquals("UNSUPPORTED_FORMAT", ((Map<?, ?>) res.getBody()).get("code"));
    }
}
