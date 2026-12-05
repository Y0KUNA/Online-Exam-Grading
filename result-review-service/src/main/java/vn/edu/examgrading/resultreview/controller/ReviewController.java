package vn.edu.examgrading.resultreview.controller;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.examgrading.resultreview.client.SubmissionReviewClient;
import vn.edu.examgrading.resultreview.client.ExamGradingClient;

/** Council/office review projections. Candidate identity is never selected here. */
@RestController
@RequestMapping("/api/v1")
public class ReviewController {
    private final JdbcTemplate jdbc;
    private final SubmissionReviewClient submissions;
    private final ExamGradingClient grading;
    public ReviewController(JdbcTemplate jdbc, SubmissionReviewClient submissions, ExamGradingClient grading) {
        this.jdbc = jdbc;
        this.submissions = submissions;
        this.grading = grading;
    }

    /** Opens the review; the Council must still authorize REGRADE before work is assigned. */
    @PostMapping("/submissions/{submissionId}/remark")
    @Transactional
    public Map<String, Object> remark(@PathVariable UUID submissionId, @RequestBody Map<String, Object> body) {
        String reason = required(body, "reason");
        Map<String, Object> submission = submissions.submission(submissionId);
        String previousStatus = submission.get("status").toString();
        if (!"COMPLETED".equals(previousStatus) && !"FINALIZED".equals(previousStatus)) {
            throw new IllegalStateException("REMARK_NOT_ALLOWED");
        }
        Integer open = jdbc.queryForObject("select count(*) from review where submission_id=? and status in ('OPEN','ACTION_AUTHORIZED')",
            Integer.class, submissionId);
        if (open != null && open > 0) throw new IllegalStateException("REVIEW_ALREADY_OPEN");
        if ("FINALIZED".equals(previousStatus)) {
            int held = jdbc.update("""
                update final_result set retention_hold=true
                where submission_id=? and is_current and purge_status='PENDING'
                  and retention_hold=false and retention_deadline > now()
                """, submissionId);
            if (held != 1) throw new IllegalStateException("REMARK_WINDOW_CLOSED");
        }
        UUID reviewId = UUID.randomUUID();
        jdbc.update("""
            insert into review(review_id,submission_id,exam_id,reason_type,reason,status,previous_status)
            values(?,?,?,'REMARK',?,'OPEN',?)
            """, reviewId, submissionId, UUID.fromString(submission.get("examId").toString()), reason, previousStatus);
        submissions.changeStatus(submissionId, "REVIEW_REQUIRED");
        return Map.of("reviewId", reviewId, "submissionId", submissionId, "status", "OPEN", "reasonType", "REMARK");
    }
    @GetMapping("/reviews") @SuppressWarnings("null") public Map<String,Object> list(@RequestParam(required=false) UUID examId, @RequestParam(required=false) String status) {
        StringBuilder sql=new StringBuilder("select review_id as \"reviewId\",submission_id as \"submissionId\",exam_id as \"examId\",reason_type as \"reasonType\",reason,status,opened_at as \"openedAt\",resolved_at as \"resolvedAt\" from review where 1=1");
        java.util.ArrayList<Object> args=new java.util.ArrayList<>();
        if(examId!=null){ sql.append(" and exam_id=?"); args.add(examId); } if(status!=null&&!status.isBlank()){ sql.append(" and status=?"); args.add(status); } sql.append(" order by opened_at desc");
        return Map.of("items",jdbc.queryForList(sql.toString(),args.toArray()));
    }
    @GetMapping("/reviews/{reviewId}") public Map<String,Object> detail(@PathVariable UUID reviewId) {
        Map<String,Object> review=jdbc.queryForMap("select review_id as \"reviewId\",submission_id as \"submissionId\",exam_id as \"examId\",reason_type as \"reasonType\",reason,status,technical_code as \"technicalCode\",opened_at as \"openedAt\" from review where review_id=?",reviewId);
        List<Map<String,Object>> notes=jdbc.queryForList("select grader_id as \"graderId\",note,created_at as \"createdAt\" from review_note where review_id=? order by created_at",reviewId);
        // Keep reviewer identities out of the Council projection; only ordered
        // anonymous confirmed scores are exposed.
        try {
            UUID submissionId = UUID.fromString(review.get("submissionId").toString());
            @SuppressWarnings("unchecked") List<Map<String, Object>> attempts = (List<Map<String, Object>>) grading.snapshot(submissionId).getOrDefault("attempts", List.of());
            List<Map<String, Object>> scores = attempts.stream().filter(a -> !Boolean.TRUE.equals(a.get("isRegrade")))
                .map(a -> Map.<String, Object>of("attemptId", a.get("attemptId"), "totalScore", a.get("totalScore"),
                    "scores", a.getOrDefault("scores", List.of()))).toList();
            review.put("scores", scores);
            Map<String, Object> context = grading.councilContext(submissionId);
            review.put("questions", context.getOrDefault("questions", List.of()));
            review.put("anonymizedFileAccessUrl", context.get("anonymizedFileAccessUrl"));
            review.put("rubricPdfAccessUrl", context.get("rubricPdfAccessUrl"));
        } catch (RuntimeException ignored) { review.put("scores", List.of()); }
        review.put("notes",notes); return review;
    }
    /** Council decision is append-only; the office executes authorized technical actions separately. */
    @PostMapping("/reviews/{reviewId}/decision")
    @Transactional
    public Map<String,Object> decide(@PathVariable UUID reviewId, @RequestBody Map<String,Object> body) {
        String type=required(body,"decisionType"), reason=required(body,"reason");
        Map<String,Object> review=detail(reviewId);
        if (!"OPEN".equals(review.get("status"))) throw new IllegalStateException("REVIEW_ALREADY_DECIDED");
        String reasonType = review.get("reasonType").toString();
        if ("REGRADE".equals(type) && !("REMARK".equals(reasonType) || "GRADER_FLAG".equals(reasonType))) {
            throw new IllegalArgumentException("DECISION_NOT_ALLOWED");
        }
        if (!"REGRADE".equals(type) && !"DISMISS".equals(type) && !"SET_FINAL_SCORE".equals(type)) {
            throw new IllegalArgumentException("DECISION_NOT_ALLOWED");
        }
        BigDecimal score=body.get("finalScore")==null?null:new BigDecimal(body.get("finalScore").toString());
        if ("SET_FINAL_SCORE".equals(type) && (score==null || score.signum()<0)) throw new IllegalArgumentException("finalScore is required and must be non-negative");
        if ("SET_FINAL_SCORE".equals(type)) {
            BigDecimal scale = new BigDecimal(grading.snapshot(UUID.fromString(review.get("submissionId").toString())).get("scale").toString());
            if (score.compareTo(scale) > 0) throw new IllegalArgumentException("finalScore exceeds exam scale");
        }
        UUID decisionId=UUID.randomUUID(); boolean authorize="REGRADE".equals(type);
        jdbc.update("insert into council_decision(decision_id,review_id,decision_type,final_score,reason) values (?,?,?,?,?)",decisionId,reviewId,type,score,reason);
        jdbc.update("update review set status=?,authorized_action=?,resolved_at=?,version=version+1 where review_id=?",
            authorize ? "ACTION_AUTHORIZED" : "RESOLVED", authorize ? type : null,
            authorize ? null : OffsetDateTime.now(), reviewId);
        if (!authorize) {
            String previousStatus = jdbc.queryForObject("select previous_status from review where review_id=?", String.class, reviewId);
            String next = "DISMISS".equals(type) && previousStatus != null ? previousStatus : "COMPLETED";
            submissions.changeStatus(UUID.fromString(review.get("submissionId").toString()), next);
        }
        return Map.of("decisionId",decisionId,"reviewId",reviewId,"decisionType",type,"status",authorize?"ACTION_AUTHORIZED":"RESOLVED");
    }
    @PostMapping("/reviews/{reviewId}/council-decision") public Map<String,Object> legacyDecision(@PathVariable UUID reviewId,@RequestBody Map<String,Object> body) { body.put("decisionType","SET_FINAL_SCORE"); return decide(reviewId,body); }
    /** Exam Office's idempotent finalization gate. The final score is either a Council decision or the mean of confirmed regular marks. */
    @PostMapping("/submissions/{submissionId}/finalize")
    @Transactional
    @SuppressWarnings("unchecked")
    public Map<String, Object> finalize(@PathVariable UUID submissionId) {
        Map<String, Object> submission = submissions.submission(submissionId);
        String status = submission.get("status").toString();
        Map<String, Object> existing = jdbc.query("""
            select result_id as "resultId", final_score as "finalScore", version, retention_deadline as "retentionDeadline"
            from final_result where submission_id=? and is_current=true
            """, rs -> rs.next() ? Map.<String, Object>of("resultId", rs.getObject("resultId", UUID.class),
                "finalScore", rs.getBigDecimal("finalScore"), "version", rs.getInt("version"),
                "retentionDeadline", rs.getObject("retentionDeadline", OffsetDateTime.class)) : null, submissionId);
        if ("FINALIZED".equals(status) && existing != null) return Map.of("resultId", existing.get("resultId"),
            "submissionId", submissionId, "finalScore", existing.get("finalScore"), "version", existing.get("version"), "status", "FINALIZED");
        if (!"COMPLETED".equals(status)) throw new IllegalStateException("FINALIZE_NOT_ALLOWED");
        Integer open = jdbc.queryForObject("select count(*) from review where submission_id=? and status in ('OPEN','ACTION_AUTHORIZED')", Integer.class, submissionId);
        if (open != null && open > 0) throw new IllegalStateException("OPEN_REVIEW");
        Map<String, Object> snapshot = grading.snapshot(submissionId);
        List<Map<String, Object>> attempts = (List<Map<String, Object>>) snapshot.getOrDefault("attempts", List.of());
        List<BigDecimal> regular = attempts.stream().filter(a -> !Boolean.TRUE.equals(a.get("isRegrade")) && a.get("totalScore") != null)
            .map(a -> new BigDecimal(a.get("totalScore").toString())).toList();
        if (regular.isEmpty()) throw new IllegalStateException("INSUFFICIENT_GRADING");
        List<BigDecimal> council = jdbc.query("""
            select d.final_score from council_decision d join review r on r.review_id=d.review_id
            where r.submission_id=? and d.decision_type='SET_FINAL_SCORE' order by d.decided_at desc limit 1
            """, (rs, row) -> rs.getBigDecimal(1), submissionId);
        BigDecimal score = council.isEmpty() ? regular.stream().reduce(BigDecimal.ZERO, BigDecimal::add)
            .divide(BigDecimal.valueOf(regular.size()), 2, java.math.RoundingMode.HALF_UP) : council.getFirst();
        int version = existing == null ? 1 : ((Number) existing.get("version")).intValue() + 1;
        OffsetDateTime finalizedAt = OffsetDateTime.now(java.time.ZoneOffset.UTC);
        OffsetDateTime deadline = existing == null ? finalizedAt.plusYears(1) : (OffsetDateTime) existing.get("retentionDeadline");
        if (existing != null) jdbc.update("update final_result set is_current=false where result_id=?", existing.get("resultId"));
        UUID resultId = UUID.randomUUID();
        jdbc.update("""
            insert into final_result(result_id,submission_id,exam_id,final_score,decision_source,version,is_current,finalized_at,retention_deadline,retention_hold,purge_status)
            values(?,?,?,?,?,?,true,?,?,false,'PENDING')
            """, resultId, submissionId, UUID.fromString(snapshot.get("examId").toString()), score,
            council.isEmpty() ? "CROSS_GRADING_MEAN" : "COUNCIL", version, finalizedAt, deadline);
        submissions.finalizeSubmission(submissionId, finalizedAt, deadline);
        return Map.of("resultId", resultId, "submissionId", submissionId, "finalScore", score, "version", version, "status", "FINALIZED");
    }
    @GetMapping("/exams/{examId}/results") public Map<String,Object> results(@PathVariable UUID examId) { return Map.of("items",jdbc.queryForList("select result_id as \"resultId\",submission_id as \"submissionId\",final_score as \"finalScore\",decision_source as \"decisionSource\",finalized_at as \"finalizedAt\",retention_deadline as \"retentionDeadline\",purge_status as \"purgeStatus\" from final_result where exam_id=? and is_current=true order by finalized_at",examId)); }
    @GetMapping("/exams/{examId}/results/export") public ResponseEntity<String> export(@PathVariable UUID examId) {
        List<Map<String,Object>> rows=jdbc.queryForList("select submission_id,final_score,decision_source,finalized_at from final_result where exam_id=? and is_current=true order by finalized_at",examId);
        StringBuilder csv=new StringBuilder("submissionId,finalScore,decisionSource,finalizedAt\n");
        for(Map<String,Object> row:rows) csv.append(row.get("submission_id")).append(',').append(row.get("final_score")).append(',').append(row.get("decision_source")).append(',').append(row.get("finalized_at")).append('\n');
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=results-"+examId+".csv").header(HttpHeaders.CONTENT_TYPE,"text/csv; charset=utf-8").body(csv.toString());
    }
    private static String required(Map<String,Object> body,String key) { Object value=body.get(key); if(value==null||value.toString().isBlank()) throw new IllegalArgumentException(key+" is required"); return value.toString().trim(); }
}
