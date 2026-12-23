package vn.edu.examgrading.resultreview.controller;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import vn.edu.examgrading.common.outbox.JdbcOutboxPublisher;
import vn.edu.examgrading.resultreview.client.ExamGradingClient;
import vn.edu.examgrading.resultreview.client.PurgeClient;

/**
 * Endpoint nội bộ cho giao tiếp service-to-service (TICKET 02).
 * Không expose qua Gateway — chỉ các service khác truy cập được.
 */
@RestController
@RequestMapping("/internal/v1")
public class InternalReviewController {

    private static final UUID SYSTEM_ACTOR = UUID.fromString("00000000-0000-0000-0000-000000000000");
    private static final com.fasterxml.jackson.databind.ObjectMapper JSON = new com.fasterxml.jackson.databind.ObjectMapper();

    private final JdbcTemplate jdbc;
    private final ExamGradingClient examGrading;
    private final PurgeClient submissionClient;
    private final JdbcOutboxPublisher outbox;

    /** Constructor tương thích cho test tập trung (gọi status sync kiểu cũ). */
    public InternalReviewController(JdbcTemplate jdbc, ExamGradingClient examGrading, PurgeClient submissionClient) {
        this(jdbc, examGrading, submissionClient, null);
    }

    @Autowired
    public InternalReviewController(JdbcTemplate jdbc, ExamGradingClient examGrading,
            PurgeClient submissionClient, JdbcOutboxPublisher outbox) {
        this.jdbc = jdbc;
        this.examGrading = examGrading;
        this.submissionClient = submissionClient;
        this.outbox = outbox;
    }

    /**
     * Projection ẩn danh cho Council overview. Field candidate không bao giờ
     * được select hay trả về từ endpoint service-to-service này.
     */
    @GetMapping("/exams/{examId}/final-scores")
    public Map<String, Object> finalScores(@PathVariable UUID examId) {
        List<Map<String, Object>> items = jdbc.queryForList("""
            select submission_id as "submissionId", final_score as "finalScore"
            from final_result
            where exam_id=? and is_current=true
            order by finalized_at
            """, examId);
        return Map.of("items", items);
    }

    /**
     * Tạo review cho submission (do worker của Submission service gọi).
     * Request: {submissionId, examId, technicalCode, detail, reason?, createdBy?, reasonType?}
     * technicalCode ∈ TEMPLATE_SIZE_MISMATCH, TEMPLATE_MASK_ERROR, MASK_INSUFFICIENT
     * reasonType ∈ chỉ ANONYMIZATION — GRADER_FLAG đi qua
     * {@code /submissions/{id}/reviews/grader-flag}, SCORE_DIFFERENCE do đánh giá
     * §9.1 tạo, REMARK chỉ qua endpoint remark public (R04).
     */
    @PostMapping("/reviews")
    public Map<String, Object> createReview(@RequestBody Map<String, Object> body) {
        UUID submissionId = UUID.fromString(body.get("submissionId").toString());
        UUID examId = UUID.fromString(body.get("examId").toString());
        String reasonType = body.get("reasonType") != null ? body.get("reasonType").toString() : "ANONYMIZATION";
        if (!"ANONYMIZATION".equals(reasonType)) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "UNSUPPORTED_REASON_TYPE");
        }
        String technicalCode = body.get("technicalCode").toString();
        String detail = body.get("detail") != null ? body.get("detail").toString() : null;
        String reason = body.get("reason") != null ? body.get("reason").toString() : null;
        UUID createdBy = body.get("createdBy") != null
            ? UUID.fromString(body.get("createdBy").toString()) : null;
        Integer fileVersion = body.get("fileVersion") != null
            ? Integer.valueOf(body.get("fileVersion").toString()) : null;

        // §3.2/D-21 + hợp đồng nội bộ spec §10: tối đa một review chưa đóng mỗi
        // submission (cũng được enforce bởi uq_review_one_unclosed). Retry của
        // cùng một request logic (cùng technicalCode + fileVersion) replay review
        // đã có; request khác biệt thật → 409.
        List<Map<String, Object>> unclosed = jdbc.queryForList("""
            SELECT review_id, status, technical_code, detail->>'fileVersion' AS fv
            FROM review
            WHERE submission_id = ? AND status IN ('OPEN','ACTION_AUTHORIZED')
            LIMIT 1
            """, submissionId);
        if (!unclosed.isEmpty()) {
            var existing = unclosed.get(0);
            Integer existingFv = existing.get("fv") == null ? null
                : Integer.valueOf(existing.get("fv").toString());
            if (technicalCode.equals(existing.get("technical_code"))
                    && Objects.equals(fileVersion, existingFv)) {
                return Map.of(
                    "reviewId", existing.get("review_id"),
                    "submissionId", submissionId,
                    "status", existing.get("status")
                );
            }
            throw new ResponseStatusException(HttpStatus.CONFLICT, "REVIEW_ALREADY_OPEN");
        }

        UUID reviewId = UUID.randomUUID();
        String sql = """
            INSERT INTO review (review_id, submission_id, exam_id, reason_type, technical_code, detail, reason, status, created_by, opened_at)
            VALUES (?, ?, ?, ?, ?, jsonb_build_object('message', ?), ?, 'OPEN', ?, now())
            """;
        jdbc.update(sql, reviewId, submissionId, examId, reasonType, technicalCode, detail, reason, createdBy);

        return Map.of(
            "reviewId", reviewId,
            "submissionId", submissionId,
            "status", "OPEN"
        );
    }

    /**
     * §10/Q-04/ADR-018 (Exam&Grading → Result): một câu hỏi được lưu với
     * {@code needsReview=true} và note không rỗng. Tạo review GRADER_FLAG (T14)
     * hoặc gộp note vào review chưa đóng duy nhất của submission thành dòng
     * {@code review_note} (D-21/E-16). examId và nhãn GK/CL được resolve từ
     * grading snapshot qua {@code attemptId}; caller đã verify grader giữ
     * assignment nên không cần {@code assignments/check}. Idempotent qua
     * {@code Idempotency-Key = attemptId:flag:<questionId>} lưu trong
     * {@code idempotency_record}.
     */
    @PostMapping("/submissions/{submissionId}/reviews/grader-flag")
    @Transactional
    @SuppressWarnings("unchecked")
    public ResponseEntity<Map<String, Object>> graderFlag(@PathVariable UUID submissionId,
            @RequestBody Map<String, Object> body,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        UUID graderId = body.get("graderId") == null ? null : UUID.fromString(body.get("graderId").toString());
        UUID attemptId = body.get("attemptId") == null ? null : UUID.fromString(body.get("attemptId").toString());
        String reason = body.get("reason") == null ? null : body.get("reason").toString();
        if (graderId == null || attemptId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "GRADER_ID_AND_ATTEMPT_ID_REQUIRED");
        }
        if (reason == null || reason.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "REASON_REQUIRED");
        }

        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            var stored = jdbc.queryForList("""
                select response_code, response_body::text as response_body from idempotency_record
                where actor_id=? and operation='grader-flag' and idempotency_key=?
                """, SYSTEM_ACTOR, idempotencyKey);
            if (!stored.isEmpty()) {
                var row = stored.get(0);
                return ResponseEntity.status(((Number) row.get("response_code")).intValue())
                    .body(parseJsonObject(row.get("response_body")));
            }
        }

        Map<String, Object> snapshot;
        try {
            snapshot = examGrading.gradingSnapshot(submissionId);
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "GRADING_SNAPSHOT_UNAVAILABLE");
        }
        List<Map<String, Object>> attempts = snapshot.get("attempts") instanceof List<?> l
            ? (List<Map<String, Object>>) l : List.of();
        Map<String, Object> attempt = attempts.stream()
            .filter(a -> attemptId.toString().equals(String.valueOf(a.get("attemptId"))))
            .findFirst()
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ATTEMPT_NOT_FOUND"));
        UUID examId = snapshot.get("examId") == null ? null : asUuid(snapshot.get("examId"));
        String label = attempt.get("label") == null ? null : attempt.get("label").toString();

        Map<String, Object> outcome;
        int status;
        Map<String, Object> merged = mergeFlagNote(submissionId, graderId, label, reason);
        if (merged != null) {
            outcome = merged;
            status = 200;
        } else {
            UUID reviewId = UUID.randomUUID();
            String detail;
            try {
                detail = JSON.writeValueAsString(Map.of("attemptId", attemptId, "graderId", graderId));
            } catch (Exception e) {
                detail = "{}";
            }
            try {
                jdbc.update("""
                    insert into review(review_id,submission_id,exam_id,reason_type,reason,status,detail,created_by,opened_at)
                    values(?,?,?,'GRADER_FLAG',?,'OPEN',cast(? as jsonb),?,now())
                    """, reviewId, submissionId, examId, reason, detail, graderId);
            } catch (DataIntegrityViolationException e) {
                // uq_review_one_unclosed: request đồng thời đã thắng — gộp note thay thế.
                merged = mergeFlagNote(submissionId, graderId, label, reason);
                if (merged == null) throw e;
                outcome = merged;
                status = 200;
                return finishFlag(outcome, status, idempotencyKey);
            }
            outcome = new java.util.HashMap<>(Map.of(
                "reviewId", reviewId, "submissionId", submissionId, "status", "OPEN"));
            status = 201;
            // T14: đưa GRADING → REVIEW_REQUIRED (outbox §12, cùng tx).
            outcome = statusEvent(outcome, submissionId, "REVIEW_REQUIRED", "GRADING", 100, "GRADER_FLAG",
                "grader-flag:" + reviewId);
        }
        return finishFlag(outcome, status, idempotencyKey);
    }

    /** D-21/E-16: gắn flag thành note trên review chưa đóng, nếu có. */
    private Map<String, Object> mergeFlagNote(UUID submissionId, UUID graderId, String label, String reason) {
        var unclosed = jdbc.queryForList("""
            select review_id from review
            where submission_id=? and status in ('OPEN','ACTION_AUTHORIZED') limit 1
            """, submissionId);
        if (unclosed.isEmpty()) return null;
        UUID reviewId = (UUID) unclosed.get(0).get("review_id");
        jdbc.update("""
            insert into review_note(note_id,review_id,author_id,author_label,text,created_at)
            values(?,?,?,?,?,now())
            """, UUID.randomUUID(), reviewId, graderId, label, reason);
        return Map.of("reviewId", reviewId, "submissionId", submissionId, "merged", true);
    }

    private ResponseEntity<Map<String, Object>> finishFlag(Map<String, Object> outcome,
            int status, String idempotencyKey) {
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            String body;
            try {
                body = JSON.writeValueAsString(outcome);
            } catch (Exception e) {
                body = "{}";
            }
            try {
                jdbc.update("""
                    insert into idempotency_record(id,actor_id,operation,idempotency_key,response_code,response_body)
                    values(?,?,'grader-flag',?,?, cast(? as jsonb))
                    """, UUID.randomUUID(), SYSTEM_ACTOR, idempotencyKey, status, body);
            } catch (DataIntegrityViolationException ignored) {
                // Replay đồng thời cùng key: response đã lưu thắng.
            }
        }
        return ResponseEntity.status(status).body(outcome);
    }

    /** Snapshot JSON deserialize cột uuid thành String — chuẩn hóa trước khi jdbc. */
    private static UUID asUuid(Object value) {
        return value instanceof UUID u ? u : UUID.fromString(String.valueOf(value));
    }

    private Map<String, Object> parseJsonObject(Object json) {
        try {
            return JSON.readValue(String.valueOf(json),
                new com.fasterxml.jackson.core.type.TypeReference<Map<String, Object>>() { });
        } catch (Exception e) {
            return Map.of();
        }
    }

    /**
     * Probe điều kiện replace-file (§4.4, do Submission service gọi):
     * {@code authorized=true} chỉ khi review chưa đóng duy nhất của submission
     * là {@code ACTION_AUTHORIZED} với {@code authorized_action=REPLACE_FILE}
     * và reason type cho phép replace (ANONYMIZATION|GRADER_FLAG, D-19).
     */
    @GetMapping("/reviews/replace-authorization")
    public Map<String, Object> replaceAuthorization(@RequestParam UUID submissionId) {
        var rows = jdbc.queryForList("""
            SELECT review_id, reason_type, status, authorized_action
            FROM review
            WHERE submission_id = ? AND status IN ('OPEN','ACTION_AUTHORIZED')
            ORDER BY opened_at DESC LIMIT 1
            """, submissionId);
        if (rows.isEmpty()) {
            // Chịu retry (§4.4): complete trước có thể đã resolve review —
            // báo lại để saga hoàn tất idempotent.
            Integer resolved = jdbc.queryForObject("""
                SELECT COUNT(*) FROM review
                WHERE submission_id = ? AND status = 'RESOLVED' AND resolution_type = 'REPLACE_FILE'
                """, Integer.class, submissionId);
            return resolved != null && resolved > 0
                ? Map.of("authorized", true, "resolvedReplaceFile", true)
                : Map.of("authorized", false);
        }
        var row = rows.get(0);
        String status = (String) row.get("status");
        String reasonType = (String) row.get("reason_type");
        String action = (String) row.get("authorized_action");
        boolean authorized = "ACTION_AUTHORIZED".equals(status)
            && "REPLACE_FILE".equals(action)
            && ("ANONYMIZATION".equals(reasonType) || "GRADER_FLAG".equals(reasonType));
        return Map.of(
            "authorized", authorized,
            "reviewId", row.get("review_id"),
            "reasonType", reasonType == null ? "" : reasonType,
            "status", status,
            "authorizedAction", action == null ? "" : action
        );
    }

    /**
     * Probe authorization retry (§4.1 T17/T18, do Submission service gọi):
     * trạng thái của một review cụ thể — status, authorized_action,
     * technical_code.
     */
    @GetMapping("/reviews/{reviewId}/state")
    public Map<String, Object> reviewState(@PathVariable UUID reviewId) {
        var rows = jdbc.queryForList("""
            SELECT review_id, submission_id, status, authorized_action, technical_code, reason_type
            FROM review WHERE review_id = ?
            """, reviewId);
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "REVIEW_NOT_FOUND");
        }
        var r = rows.get(0);
        return Map.of(
            "reviewId", r.get("review_id"),
            "submissionId", r.get("submission_id"),
            "status", r.get("status"),
            "authorizedAction", r.get("authorized_action") == null ? "" : r.get("authorized_action"),
            "technicalCode", r.get("technical_code") == null ? "" : r.get("technical_code"),
            "reasonType", r.get("reason_type") == null ? "" : r.get("reason_type")
        );
    }

    /**
     * §4.1: tiêu thụ authorization của hội đồng — ACTION_AUTHORIZED →
     * RESOLVED(resolutionType). Idempotent: replay cùng resolution là no-op;
     * resolution khác trên review đã đóng → 409.
     */
    @PostMapping("/reviews/resolve-action")
    public Map<String, Object> resolveAction(@RequestBody Map<String, Object> body) {
        UUID reviewId = UUID.fromString(body.get("reviewId").toString());
        String resolution = body.get("resolutionType").toString();
        var rows = jdbc.queryForList("""
            SELECT status, resolution_type FROM review WHERE review_id = ?
            """, reviewId);
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "REVIEW_NOT_FOUND");
        }
        var r = rows.get(0);
        String status = (String) r.get("status");
        if ("RESOLVED".equals(status)) {
            if (resolution.equals(r.get("resolution_type"))) {
                return Map.of("reviewId", reviewId, "status", "RESOLVED");
            }
            throw new ResponseStatusException(HttpStatus.CONFLICT, "REVIEW_ALREADY_DECIDED");
        }
        if (!"ACTION_AUTHORIZED".equals(status)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "REVIEW_NOT_AUTHORIZED");
        }
        jdbc.update("""
            UPDATE review SET status='RESOLVED', resolution_type=?, resolved_at=now()
            WHERE review_id=? AND status='ACTION_AUTHORIZED'
            """, resolution, reviewId);
        return Map.of("reviewId", reviewId, "status", "RESOLVED");
    }

    /**
     * Trigger đánh giá §9.1 (Exam&Grading → Result, spec 05 attempt-confirmed).
     * Idempotent theo bản chất: mỗi call đánh giá lại trạng thái snapshot
     * hiện tại, và cả guard review chưa đóng lẫn unique index review cùng
     * status replay đều chặn trùng. Idempotency tự nhiên thay cho stored
     * response record ở đây.
     */
    // Canonical: spec-10 §4.2 `attempts-confirmed`; `attempt-confirmed` (số ít)
    // là alias theo spec-05 v1.2 — cùng handler, cùng ngữ nghĩa idempotent.
    @PostMapping({"/submissions/{submissionId}/attempts-confirmed",
                  "/submissions/{submissionId}/attempt-confirmed"})
    @Transactional
    public Map<String, Object> attemptConfirmed(@PathVariable UUID submissionId,
            @RequestBody Map<String, Object> body,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        // §12 receiver idempotency: outbox relay có thể giao lại cùng event;
        // response đã lưu replay mà không chạy lại đánh giá.
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            var stored = jdbc.queryForList("""
                select response_body::text as response_body from idempotency_record
                where actor_id=? and operation='attempts-confirmed' and idempotency_key=?
                """, SYSTEM_ACTOR, idempotencyKey);
            if (!stored.isEmpty()) {
                return parseJsonObject(stored.get(0).get("response_body"));
            }
        }
        Map<String, Object> outcome = evaluateConfirmed(submissionId, body);
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            String responseBody;
            try {
                responseBody = JSON.writeValueAsString(outcome);
            } catch (Exception e) {
                responseBody = "{}";
            }
            try {
                jdbc.update("""
                    insert into idempotency_record(id,actor_id,operation,idempotency_key,response_code,response_body)
                    values(?,?,'attempts-confirmed',?,?, cast(? as jsonb))
                    """, UUID.randomUUID(), SYSTEM_ACTOR, idempotencyKey, 200, responseBody);
            } catch (DataIntegrityViolationException ignored) {
                // Replay đồng thời cùng key: người ghi trước thắng.
            }
        }
        return outcome;
    }

    /** Tiện cho test — không idempotency key. */
    Map<String, Object> attemptConfirmed(UUID submissionId, Map<String, Object> body) {
        return attemptConfirmed(submissionId, body, null);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> evaluateConfirmed(UUID submissionId, Map<String, Object> body) {
        Map<String, Object> snapshot;
        try {
            snapshot = examGrading.gradingSnapshot(submissionId);
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "GRADING_SNAPSHOT_UNAVAILABLE");
        }
        List<Map<String, Object>> attempts = snapshot.get("attempts") instanceof List<?> l
            ? (List<Map<String, Object>>) l : List.of();

        // T26: attempt is_regrade đã CONFIRMED mở lại review đã authorize REGRADE.
        var authorized = jdbc.queryForList("""
            select review_id from review
            where submission_id = ? and status = 'ACTION_AUTHORIZED' and authorized_action = 'REGRADE'
            limit 1
            """, submissionId);
        if (!authorized.isEmpty()) {
            var regrade = attempts.stream()
                .filter(a -> Boolean.TRUE.equals(a.get("isRegrade")) && "CONFIRMED".equals(a.get("status")))
                .findFirst();
            if (regrade.isPresent()) {
                jdbc.update("""
                    update review set status='OPEN', regrade_attempt_id=?, authorized_action=null,
                        version=version+1
                    where review_id=? and status='ACTION_AUTHORIZED'
                    """, asUuid(regrade.get().get("attemptId")), authorized.get(0).get("review_id"));
                return statusEvent(Map.of("result", "T26"), submissionId,
                    "REVIEW_REQUIRED", "GRADING", 100, "REGRADE",
                    "t26:" + authorized.get(0).get("review_id"));
            }
        }

        // Q-05/D-21: review chưa đóng đóng băng việc đánh giá.
        Integer unclosed = jdbc.queryForObject("""
            select count(*) from review where submission_id=? and status in ('OPEN','ACTION_AUTHORIZED')
            """, Integer.class, submissionId);
        if (unclosed != null && unclosed > 0) {
            return Map.of("result", "SKIPPED_OPEN_REVIEW");
        }

        List<Map<String, Object>> confirmed = attempts.stream()
            .filter(a -> "CONFIRMED".equals(a.get("status")) && !Boolean.TRUE.equals(a.get("isRegrade")))
            .toList();
        boolean cross = Boolean.TRUE.equals(snapshot.get("crossGradingEnabled"));
        int required = cross ? ((Number) snapshot.getOrDefault("graderCount", 1)).intValue() : 1;
        if (confirmed.size() < required) {
            return Map.of("result", "WAITING", "confirmed", confirmed.size(), "required", required);
        }

        boolean withinThreshold = true;
        BigDecimal maxDiff = BigDecimal.ZERO;
        if (cross) {
            BigDecimal threshold = new BigDecimal(String.valueOf(snapshot.get("threshold")));
            List<BigDecimal> totals = confirmed.stream()
                .map(a -> a.get("totalScore") == null ? BigDecimal.ZERO : new BigDecimal(a.get("totalScore").toString()))
                .toList();
            outer:
            for (int i = 0; i < totals.size(); i++) {
                for (int j = i + 1; j < totals.size(); j++) {
                    BigDecimal diff = totals.get(i).subtract(totals.get(j)).abs();
                    if (diff.compareTo(threshold) > 0) { withinThreshold = false; maxDiff = diff; break outer; }
                    if (diff.compareTo(maxDiff) > 0) maxDiff = diff;
                }
            }
        }

        if (withinThreshold) {
            // T13
            return statusEvent(Map.of("result", "COMPLETED"), submissionId,
                "COMPLETED", "GRADING", 100, null, "completed:" + submissionId);
        }

        // T14: tạo review SCORE_DIFFERENCE trước, rồi mới chuyển submission.
        UUID reviewId = UUID.randomUUID();
        String detail;
        try {
            detail = JSON.writeValueAsString(Map.of(
                "threshold", snapshot.get("threshold"),
                "maxPairDiff", maxDiff,
                "totals", confirmed.stream().map(a -> Map.of(
                    "attemptId", a.get("attemptId"), "graderId", a.get("graderId"),
                    "totalScore", a.get("totalScore"))).toList()));
        } catch (Exception e) {
            detail = "{}";
        }
        try {
            jdbc.update("""
                insert into review(review_id,submission_id,exam_id,reason_type,reason,status,detail,created_by,opened_at)
                values(?,?,?,'SCORE_DIFFERENCE',?,'OPEN',cast(? as jsonb),?,now())
                """, reviewId, submissionId, asUuid(snapshot.get("examId")),
                "Chênh lệch điểm giữa các giám khảo", detail, SYSTEM_ACTOR);
        } catch (DataIntegrityViolationException e) {
            // Đánh giá đồng thời đã mở review — cứ tiếp tục chuyển status.
        }
        return statusEvent(Map.of("result", "REVIEW_REQUIRED", "reason", "SCORE_DIFFERENCE"),
            submissionId, "REVIEW_REQUIRED", "GRADING", 100, "SCORE_DIFFERENCE",
            "score-diff:" + reviewId);
    }

    /**
     * §12: enqueue chuyển trạng thái submission trong cùng transaction để
     * relay giao tin cậy. Đường sync cũ giữ lại cho test khởi tạo controller
     * không có publisher.
     */
    private Map<String, Object> statusEvent(Map<String, Object> outcome, UUID submissionId,
            String newStatus, String expectedStatus, int progress, String reasonCode,
            String idempotencyKey) {
        if (outbox != null) {
            Map<String, Object> payload = new java.util.HashMap<>();
            payload.put("newStatus", newStatus);
            payload.put("progress", progress);
            if (expectedStatus != null) payload.put("expectedStatus", expectedStatus);
            if (reasonCode != null) payload.put("reasonCode", reasonCode);
            try {
                outbox.enqueue(submissionId, "submission.status", "submission-service",
                    JSON.writeValueAsString(payload), idempotencyKey);
            } catch (Exception e) {
                throw new IllegalStateException("OUTBOX_ENQUEUE_FAILED", e);
            }
            return outcome;
        }
        return statusSync(outcome, submissionId, newStatus, expectedStatus, progress, reasonCode);
    }

    /** Gọi status có chịu lỗi sync: đánh giá đã commit local rồi. */
    private Map<String, Object> statusSync(Map<String, Object> outcome, UUID submissionId,
            String newStatus, String expectedStatus, int progress, String reasonCode) {
        try {
            submissionClient.changeStatus(submissionId, newStatus, expectedStatus, progress, reasonCode);
            return outcome;
        } catch (Exception e) {
            Map<String, Object> pending = new java.util.HashMap<>(outcome);
            pending.put("statusSync", "PENDING");
            return pending;
        }
    }

    /**
     * §4.4 bước saga: đóng review chưa đóng của submission thành
     * RESOLVED(REPLACE_FILE). Idempotent — replay là no-op.
     */
    @PostMapping("/reviews/resolve-replace")
    public Map<String, Object> resolveReplace(@RequestBody Map<String, Object> body) {
        UUID submissionId = UUID.fromString(body.get("submissionId").toString());
        int moved = jdbc.update("""
            UPDATE review
            SET status = 'RESOLVED', resolution_type = 'REPLACE_FILE', resolved_at = now()
            WHERE submission_id = ? AND status IN ('OPEN','ACTION_AUTHORIZED')
            """, submissionId);
        return Map.of("submissionId", submissionId, "resolved", moved);
    }
}
