package vn.edu.examgrading.examgrading.controller;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import vn.edu.examgrading.common.security.HmacSigner;
import vn.edu.examgrading.examgrading.service.AssignmentService;

/**
 * Signed service-only endpoints under /internal/v1/grading. The Gateway rejects
 * this namespace; callers are other backend services that already authorized
 * the end user.
 */
@RestController
@RequestMapping("/internal/v1/grading")
public class InternalGradingController {

    private static final Set<String> CALLERS = Set.of("submission-service");
    /** §9.3: only result-review-service orchestrates retention purge. */
    private static final Set<String> PURGE_CALLERS = Set.of("result-review-service");
    /** §9.1: only result-review-service evaluates grading snapshots. */
    private static final Set<String> SNAPSHOT_CALLERS = Set.of("result-review-service");
    private static final java.util.UUID SERVICE_ACTOR = new java.util.UUID(0L, 0L);
    private final JdbcTemplate jdbc;
    private final String secret;
    private final AssignmentService assignmentService;

    public InternalGradingController(JdbcTemplate jdbc, @Value("${app.internal.hmac-secret}") String secret,
            AssignmentService assignmentService) {
        this.jdbc = jdbc;
        this.secret = secret;
        this.assignmentService = assignmentService;
    }

    /**
     * Attempt counters for a submission, checked by Submission before allowing a
     * file replacement (§4.4): confirmed attempts block replace-file (ATTEMPTS_EXIST).
     */
    @GetMapping("/submissions/{submissionId}/attempt-summary")
    public Map<String, Object> attemptSummary(@PathVariable UUID submissionId,
        @RequestHeader("X-Service-Caller") String caller, @RequestHeader("X-Service-Request-Id") UUID requestId,
        @RequestHeader("X-Service-Timestamp") Instant timestamp, @RequestHeader("X-Service-Signature") String signature) {
        verify(caller, requestId, timestamp, signature);
        return jdbc.queryForMap("""
            select
              (select count(*) from grading_attempt t
                 join grading_assignment ga on ga.assignment_id = t.assignment_id
                where ga.submission_id = ? and t.status = 'CONFIRMED') as "confirmedCount",
              (select count(*) from grading_attempt t
                 join grading_assignment ga on ga.assignment_id = t.assignment_id
                where ga.submission_id = ? and t.status = 'DRAFT') as "draftCount",
              (select count(*) from grading_assignment
                where submission_id = ? and status in ('ASSIGNED','IN_PROGRESS')) as "openAssignmentCount"
            """, submissionId, submissionId, submissionId);
    }

    /**
     * §9.1 input for Result: exam grading config + valid confirmed grader
     * attempts with their question scores. Discarded/cancelled work is audit
     * history and must never appear as a zero-score grader in Council views.
     */
    @GetMapping("/submissions/{submissionId}/grading-snapshot")
    public Map<String, Object> gradingSnapshot(@PathVariable UUID submissionId,
        @RequestHeader("X-Service-Caller") String caller, @RequestHeader("X-Service-Request-Id") UUID requestId,
        @RequestHeader("X-Service-Timestamp") Instant timestamp, @RequestHeader("X-Service-Signature") String signature) {
        verify(caller, requestId, timestamp, signature, SNAPSHOT_CALLERS);
        var exams = jdbc.queryForList("""
            select distinct e.exam_id as "examId", e.cross_grading_enabled as "crossGradingEnabled",
                   e.grader_count as "graderCount", e.difference_threshold as "threshold"
            from exam e join grading_assignment ga on ga.exam_id = e.exam_id
            where ga.submission_id = ? limit 1
            """, submissionId);
        if (exams.isEmpty()) {
            return Map.of("attempts", java.util.List.of());
        }
        var exam = exams.getFirst();
        List<Map<String, Object>> attempts = jdbc.queryForList("""
            select t.attempt_id as "attemptId", a.grader_id as "graderId",
                   t.attempt_no as "attemptNo", t.is_regrade as "isRegrade", t.status,
                   t.total_score as "totalScore", t.confirmed_at as "confirmedAt",
                   (case when a.review_id is null then 'GK' else 'CL' end)
                   || row_number() over (partition by a.submission_id, (a.review_id is null)
                                         order by a.assigned_at, a.assignment_id) as "label"
            from grading_attempt t join grading_assignment a on a.assignment_id = t.assignment_id
            where a.submission_id = ?
              and a.status <> 'CANCELLED'
              and t.status = 'CONFIRMED'
            order by t.confirmed_at nulls last, t.attempt_no
            """, submissionId);
        for (Map<String, Object> attempt : attempts) {
            attempt.put("questionScores", jdbc.queryForList("""
                select question_id as "questionId", score, note
                from question_score where attempt_id = ? order by question_id
                """, attempt.get("attemptId")));
        }
        Map<String, Object> result = new java.util.LinkedHashMap<>();
        result.put("examId", exam.get("examId"));
        result.put("crossGradingEnabled", exam.get("crossGradingEnabled"));
        result.put("graderCount", exam.get("graderCount"));
        result.put("threshold", exam.get("threshold"));
        result.put("attempts", attempts);
        return result;
    }

    /**
     * Assignment probe for Result (R00 task 10): {@code {assigned:true}} only
     * when the grader holds a non-cancelled assignment for the submission —
     * Result calls this before creating a public GRADER_FLAG review.
     */
    @GetMapping("/submissions/{submissionId}/assignments/check")
    public Map<String, Object> assignmentCheck(@PathVariable UUID submissionId,
        @RequestParam UUID graderId,
        @RequestHeader("X-Service-Caller") String caller, @RequestHeader("X-Service-Request-Id") UUID requestId,
        @RequestHeader("X-Service-Timestamp") Instant timestamp, @RequestHeader("X-Service-Signature") String signature) {
        verify(caller, requestId, timestamp, signature, SNAPSHOT_CALLERS);
        Integer count = jdbc.queryForObject("""
            select count(*) from grading_assignment
            where submission_id=? and grader_id=? and status <> 'CANCELLED'
            """, Integer.class, submissionId, graderId);
        return Map.of("assigned", count != null && count > 0);
    }

    /**
     * Replace-file saga step (§4.4): cancels open assignments and discards DRAFT
     * attempts. Idempotent via Idempotency-Key=replacementId; replay returns the
     * stored response. 409 ATTEMPTS_EXIST when any attempt is CONFIRMED.
     */
    @PostMapping("/submissions/{submissionId}/discard-open-work")
    public Map<String, Object> discardOpenWork(@PathVariable UUID submissionId,
        @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
        @RequestHeader("X-Service-Caller") String caller, @RequestHeader("X-Service-Request-Id") UUID requestId,
        @RequestHeader("X-Service-Timestamp") Instant timestamp, @RequestHeader("X-Service-Signature") String signature) {
        verify(caller, requestId, timestamp, signature);
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            var stored = jdbc.query("""
                select response_body->>'discardedAttempts' as d, response_body->>'cancelledAssignments' as c
                from idempotency_record
                where actor_id=? and operation='discard-open-work' and idempotency_key=?
                """, (rs, n) -> {
                    Map<String, Object> m = new java.util.HashMap<>();
                    m.put("discardedAttempts", Integer.parseInt(rs.getString("d")));
                    m.put("cancelledAssignments", Integer.parseInt(rs.getString("c")));
                    return m;
                },
                SERVICE_ACTOR, idempotencyKey);
            if (!stored.isEmpty()) {
                return stored.getFirst();
            }
        }
        Map<String, Object> result;
        try {
            result = assignmentService.discardOpenWork(submissionId);
        } catch (IllegalStateException e) {
            if ("ATTEMPTS_EXIST".equals(e.getMessage())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "ATTEMPTS_EXIST");
            }
            throw e;
        }
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            String body = "{\"discardedAttempts\":" + result.get("discardedAttempts")
                + ",\"cancelledAssignments\":" + result.get("cancelledAssignments") + "}";
            try {
                jdbc.update("""
                    insert into idempotency_record(id,actor_id,operation,idempotency_key,response_code,response_body)
                    values (?,?,'discard-open-work',?,200,?::jsonb)""",
                    UUID.randomUUID(), SERVICE_ACTOR, idempotencyKey, body);
            } catch (org.springframework.dao.DuplicateKeyException ignored) {
                // Concurrent replay with the same key: the stored response wins.
            }
        }
        return result;
    }

    /**
     * §9.2 finalize snapshot (spec 05 v1.2): exam display fields for the
     * FinalResult record. {@code {examId,name,subject}}; 404 when unknown.
     */
    @GetMapping("/exams/{examId}/core")
    public Map<String, Object> examCore(@PathVariable UUID examId,
        @RequestHeader("X-Service-Caller") String caller, @RequestHeader("X-Service-Request-Id") UUID requestId,
        @RequestHeader("X-Service-Timestamp") Instant timestamp, @RequestHeader("X-Service-Signature") String signature) {
        verify(caller, requestId, timestamp, signature, SNAPSHOT_CALLERS);
        var rows = jdbc.queryForList("""
            select exam_id as "examId", name, subject from exam where exam_id=?
            """, examId);
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "NOT_FOUND");
        }
        return rows.getFirst();
    }

    /**
     * §9.2 finalize snapshot (spec 05 v1.2): exam grading scale used to bound
     * council SET_FINAL_SCORE values. {@code {examId,scale}}; 404 when unknown.
     */
    @GetMapping("/exams/{examId}/scale")
    public Map<String, Object> examScale(@PathVariable UUID examId,
        @RequestHeader("X-Service-Caller") String caller, @RequestHeader("X-Service-Request-Id") UUID requestId,
        @RequestHeader("X-Service-Timestamp") Instant timestamp, @RequestHeader("X-Service-Signature") String signature) {
        verify(caller, requestId, timestamp, signature, SNAPSHOT_CALLERS);
        var rows = jdbc.queryForList("""
            select exam_id as "examId", scale from exam where exam_id=?
            """, examId);
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "NOT_FOUND");
        }
        return rows.getFirst();
    }

    /**
     * Q-08 lifecycle gate: Submission checks {@code Exam.status=ACTIVE} before
     * accepting an upload init. {@code {examId,status}}; 404 when unknown.
     */
    @GetMapping("/exams/{examId}/status")
    public Map<String, Object> examStatus(@PathVariable UUID examId,
        @RequestHeader("X-Service-Caller") String caller, @RequestHeader("X-Service-Request-Id") UUID requestId,
        @RequestHeader("X-Service-Timestamp") Instant timestamp, @RequestHeader("X-Service-Signature") String signature) {
        verify(caller, requestId, timestamp, signature);
        var rows = jdbc.queryForList("""
            select exam_id as "examId", status from exam where exam_id=?
            """, examId);
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "NOT_FOUND");
        }
        return rows.getFirst();
    }

    /**
     * §9.4 export column map (RESULTS_EXPORT_PLAN E00): ordered question list
     * {@code {examId, questions:[{questionId,orderNo,itemCode,maxScore}]}} so
     * Result/Review can label per-question score columns Câu1…CâuN. 404 when
     * the exam is unknown.
     */
    @GetMapping("/exams/{examId}/questions")
    public Map<String, Object> examQuestions(@PathVariable UUID examId,
        @RequestHeader("X-Service-Caller") String caller, @RequestHeader("X-Service-Request-Id") UUID requestId,
        @RequestHeader("X-Service-Timestamp") Instant timestamp, @RequestHeader("X-Service-Signature") String signature) {
        verify(caller, requestId, timestamp, signature, SNAPSHOT_CALLERS);
        var exams = jdbc.queryForList("select exam_id as \"examId\" from exam where exam_id=?", examId);
        if (exams.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "NOT_FOUND");
        }
        List<Map<String, Object>> questions = jdbc.queryForList("""
            select question_id as "questionId", order_no as "orderNo",
                   item_code as "itemCode", max_score as "maxScore"
            from exam_question where exam_id=? order by order_no
            """, examId);
        return Map.of("examId", examId, "questions", questions);
    }

    /**
     * T23: Result withdraws/dismisses a REMARK review — cancel that review's
     * regrade assignments and discard their DRAFT attempts. CONFIRMED attempts
     * remain as history. Idempotent: replay finds no open work.
     */
    @PostMapping("/reviews/{reviewId}/discard-regrade")
    public Map<String, Object> discardRegrade(@PathVariable UUID reviewId,
        @RequestHeader("X-Service-Caller") String caller, @RequestHeader("X-Service-Request-Id") UUID requestId,
        @RequestHeader("X-Service-Timestamp") Instant timestamp, @RequestHeader("X-Service-Signature") String signature) {
        verify(caller, requestId, timestamp, signature, SNAPSHOT_CALLERS);
        return assignmentService.discardRegrade(reviewId);
    }

    /**
     * Retention purge command (§9.3/FR-025): deletes the submission's detailed
     * grading data — question_score rows, grading_attempt rows and
     * grading_assignment rows. Exam-level data (exam, questions, rubric) is
     * untouched. Idempotent: replay after deletion returns 200 DONE.
     */
    @DeleteMapping("/submissions/{submissionId}/detail")
    public Map<String, Object> purgeDetail(@PathVariable UUID submissionId,
        @RequestHeader("X-Service-Caller") String caller, @RequestHeader("X-Service-Request-Id") UUID requestId,
        @RequestHeader("X-Service-Timestamp") Instant timestamp, @RequestHeader("X-Service-Signature") String signature) {
        verify(caller, requestId, timestamp, signature, PURGE_CALLERS);
        jdbc.update("""
            delete from question_score where attempt_id in (
                select t.attempt_id from grading_attempt t
                join grading_assignment ga on ga.assignment_id = t.assignment_id
                where ga.submission_id = ?)
            """, submissionId);
        jdbc.update("""
            delete from grading_attempt where assignment_id in (
                select assignment_id from grading_assignment where submission_id = ?)
            """, submissionId);
        jdbc.update("delete from grading_assignment where submission_id = ?", submissionId);
        return Map.of("status", "DONE");
    }

    private void verify(String caller, UUID requestId, Instant timestamp, String signature) {
        verify(caller, requestId, timestamp, signature, CALLERS);
    }

    private void verify(String caller, UUID requestId, Instant timestamp, String signature, Set<String> allowed) {
        if (!allowed.contains(caller) || Duration.between(timestamp, Instant.now()).abs().toSeconds() > 60
                || !HmacSigner.verify(secret, caller + "\n" + requestId + "\n" + timestamp.toEpochMilli(), signature)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "INVALID_SERVICE_SIGNATURE");
        }
    }
}
