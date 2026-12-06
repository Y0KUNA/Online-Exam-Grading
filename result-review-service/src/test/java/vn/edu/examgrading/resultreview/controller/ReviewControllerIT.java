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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import vn.edu.examgrading.resultreview.client.ExamGradingClient;
import vn.edu.examgrading.resultreview.client.PurgeClient;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Integration test for {@link ReviewController} list pagination (D-06 cursor,
 * OPEN-first ordering) and detail projection against {@code result_review_it}.
 * Clients are mocked — snapshot/file-access covered elsewhere.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ReviewControllerIT {

    private JdbcTemplate jdbc;
    private ExamGradingClient examGrading;
    private PurgeClient submissionClient;
    private ReviewController controller;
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
    }

    @BeforeEach
    void clean() {
        Mockito.reset(examGrading, submissionClient);
        jdbc.update("delete from council_decision where review_id in (select review_id from review where exam_id=?)", examId);
        jdbc.update("delete from review_note where review_id in (select review_id from review where exam_id=?)", examId);
        jdbc.update("delete from review where exam_id=?", examId);
    }

    private UUID insertReview(String reasonType, String status) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
            insert into review(review_id,submission_id,exam_id,reason_type,reason,status,opened_at)
            values(?,?,?,?,?,?, now() - (random() * interval '1 day'))""",
            id, UUID.randomUUID(), examId, reasonType, "it", status);
        return id;
    }

    @Test
    void list_openFirstAndCursorPagination() {
        // 3 OPEN + 2 RESOLVED; page size 2 → unclosed first, then cursor walks all.
        for (int i = 0; i < 3; i++) insertReview("GRADER_FLAG", "OPEN");
        for (int i = 0; i < 2; i++) insertReview("SCORE_DIFFERENCE", "RESOLVED");

        Map<String, Object> page1 = controller.list(examId, null, null, null, 2);
        @SuppressWarnings("unchecked") List<Map<String, Object>> items1 =
            (List<Map<String, Object>>) page1.get("items");
        assertEquals(2, items1.size());
        assertEquals("OPEN", items1.get(0).get("status"));
        String cursor = (String) page1.get("nextCursor");
        assertNotNull(cursor);

        Map<String, Object> page2 = controller.list(examId, null, null, cursor, 2);
        @SuppressWarnings("unchecked") List<Map<String, Object>> items2 =
            (List<Map<String, Object>>) page2.get("items");
        assertEquals(2, items2.size());
        assertEquals("OPEN", items2.get(0).get("status"));

        Map<String, Object> page3 = controller.list(examId, null, null,
            (String) page2.get("nextCursor"), 2);
        @SuppressWarnings("unchecked") List<Map<String, Object>> items3 =
            (List<Map<String, Object>>) page3.get("items");
        assertEquals(1, items3.size());
        assertEquals("RESOLVED", items3.get(0).get("status"));
        assertNull(page3.get("nextCursor"));

        // no overlap between pages
        java.util.Set<Object> ids = new java.util.HashSet<>();
        for (Map<String, Object> item : items1) ids.add(item.get("reviewId"));
        for (Map<String, Object> item : items2) assertTrue(ids.add(item.get("reviewId")));
        for (Map<String, Object> item : items3) assertTrue(ids.add(item.get("reviewId")));
        assertEquals(5, ids.size());
    }

    @Test
    void list_reasonTypeFilter() {
        insertReview("GRADER_FLAG", "OPEN");
        insertReview("SCORE_DIFFERENCE", "OPEN");

        Map<String, Object> res = controller.list(examId, null, "SCORE_DIFFERENCE", null, 50);
        @SuppressWarnings("unchecked") List<Map<String, Object>> items =
            (List<Map<String, Object>>) res.get("items");
        assertEquals(1, items.size());
        assertEquals("SCORE_DIFFERENCE", items.get(0).get("reasonType"));
    }

    @Test
    void detail_fullProjection() {
        UUID reviewId = insertReview("GRADER_FLAG", "OPEN");
        UUID submissionId = jdbc.queryForObject(
            "select submission_id from review where review_id=?", UUID.class, reviewId);
        UUID graderId = UUID.randomUUID();
        jdbc.update("""
            insert into review_note(note_id,review_id,author_id,author_label,text)
            values(?,?,?,?,'câu 3 mờ')""", UUID.randomUUID(), reviewId, graderId, "GK1");
        UUID attemptId = UUID.randomUUID();
        when(examGrading.gradingSnapshot(submissionId)).thenReturn(Map.of(
            "examId", examId,
            "attempts", List.of(Map.of(
                "attemptId", attemptId.toString(), "label", "GK1", "graderId", graderId.toString(),
                "status", "CONFIRMED", "totalScore", "8.0",
                "questionScores", List.of(Map.of("questionId", "q1", "score", "4.0", "note", "ok"))))));
        when(submissionClient.anonymizedFileAccess(submissionId))
            .thenReturn(Map.of("url", "https://files/a.pdf", "expiresAt", "2026-01-01T00:00:00Z"));

        Map<String, Object> res = controller.detail(reviewId);

        assertEquals("GRADER_FLAG", res.get("reasonType"));
        assertEquals(List.of("DISMISS", "REGRADE", "REPLACE_FILE"), res.get("allowedDecisions"));
        assertEquals("https://files/a.pdf", res.get("anonymizedFileAccessUrl"));
        @SuppressWarnings("unchecked") List<Map<String, Object>> notes =
            (List<Map<String, Object>>) res.get("notes");
        assertEquals(1, notes.size());
        assertEquals("GK1", notes.get(0).get("authorLabel"));
        assertEquals(graderId.toString(), notes.get(0).get("authorId").toString());
        @SuppressWarnings("unchecked") List<Map<String, Object>> attempts =
            (List<Map<String, Object>>) res.get("attempts");
        assertEquals(1, attempts.size());
        assertEquals("GK1", attempts.get(0).get("label"));
    }
}
