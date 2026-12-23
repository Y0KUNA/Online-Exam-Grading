package vn.edu.examgrading.examgrading.controller;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.web.server.ResponseStatusException;
import vn.edu.examgrading.common.security.HmacSigner;
import vn.edu.examgrading.examgrading.client.ResultClient;
import vn.edu.examgrading.examgrading.client.SubmissionClient;
import vn.edu.examgrading.examgrading.dto.SingleReviewAssignmentRequest;
import vn.edu.examgrading.examgrading.service.AssignmentService;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration test for {@link InternalGradingController} (TICKET 05 task 9).
 * Runs against the compose PostgreSQL at localhost:5434 on the dedicated
 * {@code exam_grading_it} database; Flyway rebuilds the schema from scratch on
 * every run. Requires the docker-compose stack to be up — same convention as
 * the MinIO worker tests.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class InternalGradingControllerIT {

    private static final String SECRET = "it-hmac-secret";
    private static final String CALLER = "submission-service";

    private JdbcTemplate jdbc;
    private InternalGradingController controller;
    private AssignmentService assignments;
    private final UUID examId = UUID.randomUUID();

    private static String dbPassword() {
        String pw = System.getenv("POSTGRES_PASSWORD");
        if (pw != null && !pw.isBlank()) return pw;
        try {
            Path env = Path.of("..", ".env");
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
            "jdbc:postgresql://localhost:5434/exam_grading_it");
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
        assignments = new AssignmentService(jdbc, new SubmissionClient() {
            @Override public Map<String, Object> anonymizedAccess(UUID submissionId) { return Map.of(); }
            @Override public Map<String, Object> submission(UUID submissionId) { return Map.of("status", "GRADING"); }
            @Override public Map<String, Object> changeStatus(UUID submissionId, String newStatus,
                    String expectedStatus, int progress, String reasonCode) { return Map.of(); }
        });
        controller = new InternalGradingController(jdbc, SECRET, assignments);
        jdbc.update("insert into exam(exam_id,exam_code,name,subject) values(?,?,?,?)",
            examId, "IT-" + examId.toString().substring(0, 8), "IT Exam", "Math");
    }

    @BeforeEach
    void clean() {
        jdbc.update("delete from grading_attempt where assignment_id in (select assignment_id from grading_assignment where exam_id=?)", examId);
        jdbc.update("delete from grading_assignment where exam_id=?", examId);
        jdbc.update("delete from exam_grader where exam_id=?", examId);
        jdbc.update("delete from exam_question where exam_id=?", examId);
        jdbc.update("delete from idempotency_record where idempotency_key like 'it-%'");
        jdbc.update("update exam set status='DRAFT', cross_grading_enabled=false, grader_count=1 where exam_id=?", examId);
    }

    private UUID newAssignment(UUID submissionId, String status) {
        UUID assignmentId = UUID.randomUUID();
        jdbc.update("insert into grading_assignment(assignment_id,exam_id,submission_id,grader_id,status) values(?,?,?,?,?)",
            assignmentId, examId, submissionId, UUID.randomUUID(), status);
        return assignmentId;
    }

    private void newAttempt(UUID assignmentId, String status) {
        jdbc.update("insert into grading_attempt(attempt_id,assignment_id,status) values(?,?,?)",
            UUID.randomUUID(), assignmentId, status);
    }

    private static String sign(String caller, UUID requestId, Instant timestamp) {
        return HmacSigner.sign(SECRET, caller + "\n" + requestId + "\n" + timestamp.toEpochMilli());
    }

    private static UUID rid() { return UUID.randomUUID(); }
    private static Instant ts() { return Instant.now(); }

    @Test
    void attemptSummary_countsAcrossAssignments() {
        UUID submissionId = UUID.randomUUID();
        UUID a1 = newAssignment(submissionId, "COMPLETED");
        UUID a2 = newAssignment(submissionId, "IN_PROGRESS");
        newAssignment(submissionId, "ASSIGNED");
        newAttempt(a1, "CONFIRMED");
        newAttempt(a1, "DISCARDED");
        newAttempt(a2, "DRAFT");

        UUID requestId = rid(); Instant timestamp = ts();
        Map<String, Object> res = controller.attemptSummary(submissionId, CALLER, requestId, timestamp,
            sign(CALLER, requestId, timestamp));

        assertEquals(1L, res.get("confirmedCount"));
        assertEquals(1L, res.get("draftCount"));
        assertEquals(2L, res.get("openAssignmentCount"));
    }

    @Test
    void discardOpenWork_transitionsAndIsIdempotent() {
        UUID submissionId = UUID.randomUUID();
        UUID a1 = newAssignment(submissionId, "ASSIGNED");
        UUID a2 = newAssignment(submissionId, "IN_PROGRESS");
        newAssignment(submissionId, "COMPLETED");
        newAttempt(a1, "DRAFT");
        newAttempt(a2, "DRAFT");
        newAttempt(a1, "DISCARDED");

        UUID requestId = rid(); Instant timestamp = ts();
        Map<String, Object> res = controller.discardOpenWork(submissionId, "it-repl-1", CALLER, requestId, timestamp,
            sign(CALLER, requestId, timestamp));
        assertEquals(2, res.get("discardedAttempts"));
        assertEquals(2, res.get("cancelledAssignments"));

        // DB state: DRAFT→DISCARDED, open→CANCELLED, COMPLETED untouched
        // (3 = 2 transitioned + 1 DISCARDED fixture row)
        assertEquals(3, jdbc.queryForObject(
            "select count(*) from grading_attempt t join grading_assignment ga on ga.assignment_id=t.assignment_id "
            + "where ga.submission_id=? and t.status='DISCARDED'", Integer.class, submissionId));
        assertEquals(0, jdbc.queryForObject(
            "select count(*) from grading_attempt t join grading_assignment ga on ga.assignment_id=t.assignment_id "
            + "where ga.submission_id=? and t.status='DRAFT'", Integer.class, submissionId));
        assertEquals(2, jdbc.queryForObject(
            "select count(*) from grading_assignment where submission_id=? and status='CANCELLED'",
            Integer.class, submissionId));
        assertEquals(1, jdbc.queryForObject(
            "select count(*) from grading_assignment where submission_id=? and status='COMPLETED'",
            Integer.class, submissionId));

        // replay with same Idempotency-Key returns stored response, no double count
        Map<String, Object> replay = controller.discardOpenWork(submissionId, "it-repl-1", CALLER, requestId, timestamp,
            sign(CALLER, requestId, timestamp));
        assertEquals(2, replay.get("discardedAttempts"));
        assertEquals(2, replay.get("cancelledAssignments"));
    }

    @Test
    void discardOpenWork_confirmedAttempt_throws409() {
        UUID submissionId = UUID.randomUUID();
        UUID a1 = newAssignment(submissionId, "COMPLETED");
        newAttempt(a1, "CONFIRMED");
        newAssignment(submissionId, "ASSIGNED");

        UUID requestId = rid(); Instant timestamp = ts();
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> controller.discardOpenWork(submissionId, "it-repl-2", CALLER, requestId, timestamp,
                sign(CALLER, requestId, timestamp)));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("ATTEMPTS_EXIST", ex.getReason());

        // nothing was mutated
        assertEquals(1, jdbc.queryForObject(
            "select count(*) from grading_assignment where submission_id=? and status='ASSIGNED'",
            Integer.class, submissionId));
    }

    @Test
    void discardOpenWork_noConfirmed_isNaturallyIdempotent() {
        UUID submissionId = UUID.randomUUID();
        newAssignment(submissionId, "ASSIGNED");

        UUID requestId = rid(); Instant timestamp = ts();
        // no Idempotency-Key: second call finds no open work → zeros, no error
        controller.discardOpenWork(submissionId, null, CALLER, requestId, timestamp,
            sign(CALLER, requestId, timestamp));
        Map<String, Object> res = controller.discardOpenWork(submissionId, null, CALLER, requestId, timestamp,
            sign(CALLER, requestId, timestamp));
        assertEquals(0, res.get("discardedAttempts"));
        assertEquals(0, res.get("cancelledAssignments"));
    }

    // ---------- §9.3 retention purge ----------

    private Map<String, Object> purge(UUID submissionId, String caller) {
        UUID requestId = rid(); Instant timestamp = ts();
        return controller.purgeDetail(submissionId, caller, requestId, timestamp,
            sign(caller, requestId, timestamp));
    }

    @Test
    void purgeDetail_removesSubmissionGradingData_isIdempotent_and403ForWrongCaller() {
        UUID submissionId = UUID.randomUUID();
        UUID assignmentId = newAssignment(submissionId, "COMPLETED");
        UUID attemptId = UUID.randomUUID();
        jdbc.update("insert into grading_attempt(attempt_id,assignment_id,status) values(?,?,?)",
            attemptId, assignmentId, "CONFIRMED");
        jdbc.update("insert into question_score(attempt_id,question_id,score) values(?,?,?)",
            attemptId, UUID.randomUUID(), 7.5);
        // another submission's data must survive
        UUID otherSubmission = UUID.randomUUID();
        newAssignment(otherSubmission, "ASSIGNED");

        Map<String, Object> res = purge(submissionId, "result-review-service");
        assertEquals("DONE", res.get("status"));

        for (String table : new String[]{"question_score", "grading_attempt", "grading_assignment"}) {
            assertEquals(0, jdbc.queryForObject("select count(*) from " + table
                + (table.equals("question_score")
                    ? " where attempt_id=?" : table.equals("grading_attempt")
                        ? " where assignment_id=?" : " where submission_id=?"),
                Integer.class,
                table.equals("question_score") ? attemptId
                    : table.equals("grading_attempt") ? assignmentId : submissionId),
                table + " rows for purged submission must be gone");
        }
        // exam-level data + other submission untouched
        assertEquals(1, jdbc.queryForObject(
            "select count(*) from exam where exam_id=?", Integer.class, examId));
        assertEquals(1, jdbc.queryForObject(
            "select count(*) from grading_assignment where submission_id=?", Integer.class, otherSubmission));

        // replay → DONE
        assertEquals("DONE", purge(submissionId, "result-review-service").get("status"));

        // non-purge caller → 403 even though HMAC is valid
        UUID requestId = rid(); Instant timestamp = ts();
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> controller.purgeDetail(otherSubmission, CALLER, requestId, timestamp,
                sign(CALLER, requestId, timestamp)));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    // ---------- §9.1 grading snapshot + assignments/check (R00) ----------

    private static final String REVIEW_CALLER = "result-review-service";

    private Map<String, Object> snapshot(UUID submissionId, String caller) {
        UUID requestId = rid(); Instant timestamp = ts();
        return controller.gradingSnapshot(submissionId, caller, requestId, timestamp,
            sign(caller, requestId, timestamp));
    }

    private UUID assignment(UUID submissionId, UUID graderId, UUID reviewId, String status) {
        UUID assignmentId = UUID.randomUUID();
        jdbc.update("insert into grading_assignment(assignment_id,exam_id,submission_id,grader_id,status,review_id) values(?,?,?,?,?,?)",
            assignmentId, examId, submissionId, graderId, status, reviewId);
        return assignmentId;
    }

    @Test
    void gradingSnapshot_returnsConfigAttemptsLabelsAndScores() {
        UUID submissionId = UUID.randomUUID();
        UUID grader1 = UUID.randomUUID();
        UUID grader2 = UUID.randomUUID();
        UUID reviewId = UUID.randomUUID();
        UUID a1 = assignment(submissionId, grader1, null, "COMPLETED");
        assignment(submissionId, grader2, null, "COMPLETED");
        UUID a3 = assignment(submissionId, UUID.randomUUID(), reviewId, "CANCELLED");

        UUID attempt1 = UUID.randomUUID();
        jdbc.update("insert into grading_attempt(attempt_id,assignment_id,status,total_score,confirmed_at,attempt_no,is_regrade) values(?,?,'CONFIRMED',8.5,now(),1,false)",
            attempt1, a1);
        UUID q1 = UUID.randomUUID();
        jdbc.update("insert into question_score(attempt_id,question_id,score,note) values(?,?,?,?)",
            attempt1, q1, 8.5, "ok");
        jdbc.update("insert into grading_attempt(attempt_id,assignment_id,status,total_score,attempt_no,is_regrade) values(?,?,'DISCARDED',0,1,true)",
            UUID.randomUUID(), a3);

        Map<String, Object> res = snapshot(submissionId, REVIEW_CALLER);
        assertEquals(examId, res.get("examId"));
        assertEquals(false, res.get("crossGradingEnabled"));
        assertEquals(1, res.get("graderCount"));

        @SuppressWarnings("unchecked")
        java.util.List<Map<String, Object>> attempts = (java.util.List<Map<String, Object>>) res.get("attempts");
        assertEquals(1, attempts.size());
        Map<String, Object> confirmed = attempts.stream()
            .filter(a -> "CONFIRMED".equals(a.get("status"))).findFirst().orElseThrow();
        assertEquals(attempt1, confirmed.get("attemptId"));
        assertEquals(grader1, confirmed.get("graderId"));
        assertEquals(false, confirmed.get("isRegrade"));
        assertTrue(((Number) confirmed.get("totalScore")).doubleValue() == 8.5);
        assertTrue(confirmed.get("label").toString().startsWith("GK"));
        @SuppressWarnings("unchecked")
        java.util.List<Map<String, Object>> qs = (java.util.List<Map<String, Object>>) confirmed.get("questionScores");
        assertEquals(1, qs.size());
        assertEquals(q1, qs.getFirst().get("questionId"));
        assertFalse(attempts.stream().anyMatch(a -> Boolean.TRUE.equals(a.get("isRegrade"))));
    }

    @Test
    void attemptDetail_returnsScoresForVariantQuestions() {
        UUID submissionId = UUID.randomUUID();
        UUID variantId = UUID.randomUUID();
        UUID questionId = UUID.randomUUID();
        UUID assignmentId = assignment(submissionId, UUID.randomUUID(), null, "COMPLETED");
        UUID attemptId = UUID.randomUUID();
        jdbc.update("""
            insert into exam_variant(variant_id,exam_id,variant_code,version,total_score,rubric_file_name,rubric_object_key)
            values(?,?,?,1,10,'rubric.pdf','rubrics/test.pdf')
            """, variantId, examId, "V-" + variantId);
        jdbc.update("""
            insert into exam_variant_question(variant_question_id,variant_id,question_no,item_code,max_score,order_no)
            values(?,?,1,'C1',10,1)
            """, questionId, variantId);
        jdbc.update("update grading_assignment set variant_id=? where assignment_id=?", variantId, assignmentId);
        jdbc.update("""
            insert into grading_attempt(attempt_id,assignment_id,status,total_score,attempt_no,is_regrade)
            values(?,?,'CONFIRMED',8.5,1,false)
            """, attemptId, assignmentId);
        jdbc.update("insert into question_score(attempt_id,question_id,score) values(?,?,8.5)",
            attemptId, questionId);

        Map<String, Object> detail = assignments.attemptDetail(attemptId);

        @SuppressWarnings("unchecked")
        java.util.List<Map<String, Object>> scores = (java.util.List<Map<String, Object>>) detail.get("scores");
        assertEquals(1, scores.size());
        assertEquals(questionId, scores.getFirst().get("questionId"));
        assertEquals(1, ((Number) scores.getFirst().get("orderNo")).intValue());
        assertEquals(8.5, ((Number) scores.getFirst().get("score")).doubleValue());
    }

    @Test
    void gradingSnapshot_rejectsNonReviewCaller() {
        UUID submissionId = UUID.randomUUID();
        UUID requestId = rid(); Instant timestamp = ts();
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> controller.gradingSnapshot(submissionId, CALLER, requestId, timestamp,
                sign(CALLER, requestId, timestamp)));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    @Test
    void assignmentCheck_reportsLiveAssignmentOnly() {
        UUID submissionId = UUID.randomUUID();
        UUID graderId = UUID.randomUUID();
        UUID other = UUID.randomUUID();
        assignment(submissionId, graderId, null, "ASSIGNED");
        assignment(submissionId, other, null, "CANCELLED");

        java.util.function.BiFunction<UUID, UUID, Map<String, Object>> check = (sid, gid) -> {
            UUID requestId = rid(); Instant timestamp = ts();
            return controller.assignmentCheck(sid, gid, REVIEW_CALLER, requestId, timestamp,
                sign(REVIEW_CALLER, requestId, timestamp));
        };
        assertEquals(true, check.apply(submissionId, graderId).get("assigned"));
        assertEquals(false, check.apply(submissionId, other).get("assigned"));
        assertEquals(false, check.apply(UUID.randomUUID(), graderId).get("assigned"));
    }

    // ---------- SINGLE_REVIEW assignment (R00 task 7) ----------

    private AssignmentService singleReviewService(UUID submissionId, UUID reviewId,
            java.util.concurrent.atomic.AtomicReference<String[]> statusCalls) {
        SubmissionClient subs = new SubmissionClient() {
            @Override public Map<String, Object> anonymizedAccess(UUID id) { return Map.of(); }
            @Override public Map<String, Object> submission(UUID id) {
                return Map.of("status", "REVIEW_REQUIRED");
            }
            @Override public Map<String, Object> changeStatus(UUID id, String newStatus,
                    String expectedStatus, int progress, String reasonCode) {
                statusCalls.set(new String[]{newStatus, expectedStatus});
                return Map.of();
            }
        };
        ResultClient result = new ResultClient() {
            @Override public void graderFlag(UUID sid, UUID gid, UUID aid, UUID qid, String reason) { }
            @Override public void attemptConfirmed(UUID sid, UUID aid) { }
            @Override public Map<String, Object> reviewState(UUID rid) {
                // Matches JSON deserialization in HttpResultClient: UUIDs are Strings.
                return Map.of("reviewId", rid.toString(), "submissionId", submissionId.toString(),
                    "status", "ACTION_AUTHORIZED", "authorizedAction", "REGRADE");
            }
        };
        return new AssignmentService(jdbc, subs, null, null, result);
    }

    @Test
    void singleReviewAssign_createsRegradeAssignmentAndSyncsStatus() {
        UUID submissionId = UUID.randomUUID();
        UUID graderId = UUID.randomUUID();
        UUID reviewId = UUID.randomUUID();
        // prior normal grading must exist for the exam lookup
        assignment(submissionId, UUID.randomUUID(), null, "COMPLETED");
        java.util.concurrent.atomic.AtomicReference<String[]> calls =
            new java.util.concurrent.atomic.AtomicReference<>();
        AssignmentService svc = singleReviewService(submissionId, reviewId, calls);

        Map<String, Object> res = svc.singleReviewAssign(submissionId,
            new SingleReviewAssignmentRequest(graderId, "SINGLE_REVIEW", true, reviewId));
        assertEquals(true, res.get("isRegrade"));
        assertEquals("ASSIGNED", res.get("status"));

        Map<String, Object> row = jdbc.queryForMap(
            "select review_id as \"reviewId\", status from grading_assignment where assignment_id=?",
            res.get("assignmentId"));
        assertEquals(reviewId, row.get("reviewId"));
        // T15b: REVIEW_REQUIRED → GRADING synced after the call
        assertArrayEquals(new String[]{"GRADING", "REVIEW_REQUIRED"}, calls.get());

        // idempotent replay returns the same assignment
        Map<String, Object> replay = svc.singleReviewAssign(submissionId,
            new SingleReviewAssignmentRequest(graderId, "SINGLE_REVIEW", true, reviewId));
        assertEquals(res.get("assignmentId"), replay.get("assignmentId"));
    }

    @Test
    void singleReviewAssign_rejectsUnauthorizedReview() {
        UUID submissionId = UUID.randomUUID();
        UUID reviewId = UUID.randomUUID();
        assignment(submissionId, UUID.randomUUID(), null, "COMPLETED");
        java.util.concurrent.atomic.AtomicReference<String[]> calls =
            new java.util.concurrent.atomic.AtomicReference<>();
        singleReviewService(submissionId, reviewId, calls);
        // stub returns REGRADE but for a different submission → mismatch 409
        UUID otherSubmission = UUID.randomUUID();
        AssignmentService wrongSubmission = new AssignmentService(jdbc,
            new SubmissionClient() {
                @Override public Map<String, Object> anonymizedAccess(UUID id) { return Map.of(); }
                @Override public Map<String, Object> submission(UUID id) { return Map.of("status", "REVIEW_REQUIRED"); }
                @Override public Map<String, Object> changeStatus(UUID id, String n, String e, int p, String r) { return Map.of(); }
            }, null, null, new ResultClient() {
                @Override public void graderFlag(UUID sid, UUID gid, UUID aid, UUID qid, String reason) { }
                @Override public void attemptConfirmed(UUID sid, UUID aid) { }
                @Override public Map<String, Object> reviewState(UUID rid) {
                    return Map.of("reviewId", rid, "submissionId", otherSubmission,
                        "status", "ACTION_AUTHORIZED", "authorizedAction", "REGRADE");
                }
            });
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> wrongSubmission.singleReviewAssign(submissionId,
                new SingleReviewAssignmentRequest(UUID.randomUUID(), "SINGLE_REVIEW", true, reviewId)));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("REVIEW_SUBMISSION_MISMATCH", ex.getReason());
    }

    // ---------- FR-002/BR-001: criterion score breakdown (G6) ----------

    private UUID draftAttemptWithQuestion() {
        UUID questionId = UUID.randomUUID();
        jdbc.update("insert into exam_question(question_id,exam_id,item_code,order_no,content,max_score,required) values(?,?,?,?,?,?,?)",
            questionId, examId, "C1", 1, "Câu 1", new java.math.BigDecimal("10"), true);
        UUID submissionId = UUID.randomUUID();
        UUID assignmentId = newAssignment(submissionId, "IN_PROGRESS");
        UUID attemptId = UUID.randomUUID();
        jdbc.update("insert into grading_attempt(attempt_id,assignment_id,status) values(?,?,?)",
            attemptId, assignmentId, "DRAFT");
        return attemptId;
    }

    private UUID insertCriterion(UUID questionId, String label, String maxScore, int orderNo) {
        UUID criterionId = UUID.randomUUID();
        jdbc.update("insert into criterion(criterion_id,question_id,label,max_score,order_no) values(?,?,?,?,?)",
            criterionId, questionId, label, new java.math.BigDecimal(maxScore), orderNo);
        return criterionId;
    }

    private UUID questionIdOf(UUID attemptId) {
        return jdbc.queryForObject("""
            select q.question_id from exam_question q
            join grading_assignment a on a.exam_id=q.exam_id
            join grading_attempt t on t.assignment_id=a.assignment_id
            where t.attempt_id=? limit 1
            """, UUID.class, attemptId);
    }

    @Test
    void saveScores_criterionBreakdown_validatesAndStoresJson() {
        UUID attemptId = draftAttemptWithQuestion();
        UUID questionId = questionIdOf(attemptId);
        UUID c1 = insertCriterion(questionId, "A", "6", 1);
        UUID c2 = insertCriterion(questionId, "B", "4", 2);

        Map<String, Object> result = assignments.saveScores(attemptId,
            new vn.edu.examgrading.examgrading.dto.SaveScoresRequest(java.util.List.of(
                new vn.edu.examgrading.examgrading.dto.SaveScoresRequest.QuestionScore(questionId,
                    new java.math.BigDecimal("7"), null, null,
                    java.util.List.of(
                        new vn.edu.examgrading.examgrading.dto.SaveScoresRequest.CriterionScore(c1, new java.math.BigDecimal("4")),
                        new vn.edu.examgrading.examgrading.dto.SaveScoresRequest.CriterionScore(c2, new java.math.BigDecimal("3")))))));

        assertEquals(1, result.get("savedCount"));
        String stored = jdbc.queryForObject(
            "select criterion_scores::text from question_score where attempt_id=? and question_id=?",
            String.class, attemptId, questionId);
        assertNotNull(stored);
        assertTrue(stored.contains(c1.toString()));
        assertTrue(stored.contains(c2.toString()));
    }

    @Test
    void saveScores_criterionBreakdown_sumMismatch_throws422() {
        UUID attemptId = draftAttemptWithQuestion();
        UUID questionId = questionIdOf(attemptId);
        UUID c1 = insertCriterion(questionId, "A", "6", 1);
        UUID c2 = insertCriterion(questionId, "B", "4", 2);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> assignments.saveScores(attemptId,
                new vn.edu.examgrading.examgrading.dto.SaveScoresRequest(java.util.List.of(
                    new vn.edu.examgrading.examgrading.dto.SaveScoresRequest.QuestionScore(questionId,
                        new java.math.BigDecimal("7"), null, null,
                        java.util.List.of(
                            new vn.edu.examgrading.examgrading.dto.SaveScoresRequest.CriterionScore(c1, new java.math.BigDecimal("4")),
                            new vn.edu.examgrading.examgrading.dto.SaveScoresRequest.CriterionScore(c2, new java.math.BigDecimal("2"))))))));
        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, ex.getStatusCode());
        assertEquals("CRITERIA_SUM_MISMATCH", ex.getReason());
        assertEquals(0, jdbc.queryForObject(
            "select count(*) from question_score where attempt_id=?", Integer.class, attemptId));
    }

    @Test
    void saveScores_criterionBreakdown_unknownCriterion_throws422() {
        UUID attemptId = draftAttemptWithQuestion();
        UUID questionId = questionIdOf(attemptId);
        insertCriterion(questionId, "A", "10", 1);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> assignments.saveScores(attemptId,
                new vn.edu.examgrading.examgrading.dto.SaveScoresRequest(java.util.List.of(
                    new vn.edu.examgrading.examgrading.dto.SaveScoresRequest.QuestionScore(questionId,
                        new java.math.BigDecimal("7"), null, null,
                        java.util.List.of(
                            new vn.edu.examgrading.examgrading.dto.SaveScoresRequest.CriterionScore(UUID.randomUUID(), new java.math.BigDecimal("7"))))))));
        assertEquals("CRITERIA_SUM_MISMATCH", ex.getReason());
    }

    // ---------- G3: exam_grader registry enforcement in bulkAssign ----------

    private void activateExam() {
        jdbc.update("update exam set status='ACTIVE' where exam_id=?", examId);
    }

    @Test
    void bulkAssign_registeredGrader_succeeds_unregistered_throws422() {
        activateExam();
        UUID registered = UUID.randomUUID();
        jdbc.update("insert into exam_grader(exam_id,user_id) values(?,?)", examId, registered);
        UUID submissionId = UUID.randomUUID();

        Map<String, Object> ok = assignments.bulkAssign(examId,
            new vn.edu.examgrading.examgrading.dto.BulkAssignmentRequest(
                java.util.List.of(submissionId), java.util.List.of(registered)));
        assertEquals(1, ((java.util.List<?>) ok.get("created")).size());

        UUID otherSubmission = UUID.randomUUID();
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> assignments.bulkAssign(examId,
                new vn.edu.examgrading.examgrading.dto.BulkAssignmentRequest(
                    java.util.List.of(otherSubmission), java.util.List.of(UUID.randomUUID()))));
        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, ex.getStatusCode());
        assertEquals("GRADER_NOT_REGISTERED", ex.getReason());
        assertEquals(0, jdbc.queryForObject(
            "select count(*) from grading_assignment where submission_id=?", Integer.class, otherSubmission));
    }

    @Test
    void bulkAssign_emptyRegistry_fallsBackToAnyGrader() {
        activateExam();
        UUID submissionId = UUID.randomUUID();
        Map<String, Object> result = assignments.bulkAssign(examId,
            new vn.edu.examgrading.examgrading.dto.BulkAssignmentRequest(
                java.util.List.of(submissionId), java.util.List.of(UUID.randomUUID())));
        assertEquals(1, ((java.util.List<?>) result.get("created")).size());
    }

    @Test
    void bulkAssign_distributesSelectedPoolRoundRobin_forSingleAndCrossGrading() {
        activateExam();
        java.util.List<UUID> graders = java.util.List.of(
            UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());
        java.util.List<UUID> submissions = java.util.List.of(
            UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
            UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());

        Map<String, Object> single = assignments.bulkAssign(examId,
            new vn.edu.examgrading.examgrading.dto.BulkAssignmentRequest(submissions, graders));
        assertEquals(10, ((java.util.List<?>) single.get("created")).size());
        for (UUID grader : graders) {
            assertEquals(2, jdbc.queryForObject(
                "select count(*) from grading_assignment where exam_id=? and grader_id=?", Integer.class, examId, grader));
        }

        jdbc.update("delete from grading_assignment where exam_id=?", examId);
        jdbc.update("update exam set cross_grading_enabled=true, grader_count=2 where exam_id=?", examId);
        Map<String, Object> cross = assignments.bulkAssign(examId,
            new vn.edu.examgrading.examgrading.dto.BulkAssignmentRequest(submissions, graders));
        assertEquals(20, ((java.util.List<?>) cross.get("created")).size());
        for (UUID submission : submissions) {
            assertEquals(2, jdbc.queryForObject(
                "select count(distinct grader_id) from grading_assignment where submission_id=?", Integer.class, submission));
        }
        for (UUID grader : graders) {
            assertEquals(4, jdbc.queryForObject(
                "select count(*) from grading_assignment where exam_id=? and grader_id=?", Integer.class, examId, grader));
        }
    }

    @Test
    void bulkAssign_restoresCancelledCrossGradingAssignments() {
        activateExam();
        jdbc.update("update exam set cross_grading_enabled=true, grader_count=2 where exam_id=?", examId);
        UUID submissionId = UUID.randomUUID();
        UUID firstGrader = UUID.randomUUID();
        UUID secondGrader = UUID.randomUUID();
        UUID firstAssignment = UUID.randomUUID();
        UUID secondAssignment = UUID.randomUUID();
        jdbc.update("""
            insert into grading_assignment(assignment_id,exam_id,submission_id,grader_id,status)
            values(?,?,?,?, 'CANCELLED'),(?,?,?,?, 'CANCELLED')
            """, firstAssignment, examId, submissionId, firstGrader,
            secondAssignment, examId, submissionId, secondGrader);

        Map<String, Object> result = assignments.bulkAssign(examId,
            new vn.edu.examgrading.examgrading.dto.BulkAssignmentRequest(
                java.util.List.of(submissionId), java.util.List.of(firstGrader, secondGrader)));

        assertEquals(2, ((java.util.List<?>) result.get("created")).size());
        assertEquals(2, jdbc.queryForObject("""
            select count(*) from grading_assignment
            where submission_id=? and status='ASSIGNED' and review_id is null
            """, Integer.class, submissionId));
        assertEquals(2, jdbc.queryForObject(
            "select count(*) from grading_assignment where submission_id=?", Integer.class, submissionId));
    }

    @Test
    void startAttempt_ignoresDiscardedAttemptAfterAssignmentIsRestored() {
        UUID assignmentId = newAssignment(UUID.randomUUID(), "ASSIGNED");
        newAttempt(assignmentId, "DISCARDED");

        Map<String, Object> attempt = assignments.startAttempt(assignmentId);

        assertEquals("DRAFT", attempt.get("status"));
        assertEquals(2, ((Number) attempt.get("attemptNo")).intValue());
        assertEquals("IN_PROGRESS", jdbc.queryForObject(
            "select status from grading_assignment where assignment_id=?", String.class, assignmentId));
    }

    // ---------- G5: cancelAssignment (§3.2) ----------

    @Test
    void cancelAssignment_assigned_cancelsAndDiscardsDraftAttempt() {
        UUID submissionId = UUID.randomUUID();
        UUID assignmentId = newAssignment(submissionId, "IN_PROGRESS");
        newAttempt(assignmentId, "DRAFT");

        Map<String, Object> result = assignments.cancelAssignment(examId, assignmentId);
        assertEquals("CANCELLED", result.get("status"));
        assertEquals(1, result.get("discardedAttempts"));
        assertEquals("CANCELLED", jdbc.queryForObject(
            "select status from grading_assignment where assignment_id=?", String.class, assignmentId));
        assertEquals("DISCARDED", jdbc.queryForObject(
            "select status from grading_attempt where assignment_id=?", String.class, assignmentId));
    }

    @Test
    void cancelAssignment_withConfirmedAttempt_throws409() {
        UUID submissionId = UUID.randomUUID();
        UUID assignmentId = newAssignment(submissionId, "IN_PROGRESS");
        newAttempt(assignmentId, "CONFIRMED");

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> assignments.cancelAssignment(examId, assignmentId));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("ATTEMPTS_EXIST", ex.getReason());
        assertEquals("IN_PROGRESS", jdbc.queryForObject(
            "select status from grading_assignment where assignment_id=?", String.class, assignmentId));
    }

    @Test
    void cancelAssignment_completedOrForeignExam_rejected() {
        UUID submissionId = UUID.randomUUID();
        UUID completed = newAssignment(submissionId, "COMPLETED");
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> assignments.cancelAssignment(examId, completed));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertTrue(ex.getReason().startsWith("ASSIGNMENT_NOT_OPEN"));

        UUID assigned = newAssignment(submissionId, "ASSIGNED");
        ResponseStatusException notFound = assertThrows(ResponseStatusException.class,
            () -> assignments.cancelAssignment(UUID.randomUUID(), assigned));
        assertEquals(HttpStatus.NOT_FOUND, notFound.getStatusCode());
        assertEquals("ASSIGNMENT_NOT_FOUND", notFound.getReason());
        assertEquals("ASSIGNED", jdbc.queryForObject(
            "select status from grading_assignment where assignment_id=?", String.class, assigned));
    }
}
