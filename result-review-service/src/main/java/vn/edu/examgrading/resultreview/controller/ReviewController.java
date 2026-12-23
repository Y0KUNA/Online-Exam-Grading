package vn.edu.examgrading.resultreview.controller;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.OffsetDateTime;
import java.util.Base64;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.ResponseEntity;
import vn.edu.examgrading.common.outbox.JdbcOutboxPublisher;
import vn.edu.examgrading.resultreview.client.ExamGradingClient;
import vn.edu.examgrading.resultreview.client.PurgeClient;
import vn.edu.examgrading.resultreview.repository.CouncilDecisionRepository;
import vn.edu.examgrading.resultreview.repository.ReviewRepository;

/** Projection review cho hội đồng/văn phòng. Không bao giờ select định danh thí sinh ở đây. */
@RestController
@RequestMapping("/api/v1")
public class ReviewController {
    private static final String UNCLOSED_FIRST = "(case when status in ('OPEN','ACTION_AUTHORIZED') then 0 else 1 end)";
    private static final com.fasterxml.jackson.databind.ObjectMapper JSON = new com.fasterxml.jackson.databind.ObjectMapper();
    private final JdbcTemplate jdbc;
    private final ReviewRepository reviewRepository;
    private final CouncilDecisionRepository councilDecisionRepository;
    private final PurgeClient submissionClient;
    private final ExamGradingClient examGrading;
    private final JdbcOutboxPublisher outbox;
    private final int remarkWindowDays;
    private final boolean remarkAllowAfterFinalized;

    /** Constructor tương thích cho test tập trung (không cấu hình remark window). */
    public ReviewController(JdbcTemplate jdbc, PurgeClient submissionClient, ExamGradingClient examGrading) {
        this(jdbc, submissionClient, examGrading, null, 0, true);
    }

    @Autowired
    public ReviewController(JdbcTemplate jdbc, PurgeClient submissionClient, ExamGradingClient examGrading,
            JdbcOutboxPublisher outbox,
            @Value("${app.remark.window-days:0}") int remarkWindowDays,
            @Value("${app.remark.allow-after-finalized:true}") boolean remarkAllowAfterFinalized) {
        this.jdbc = jdbc; this.reviewRepository = new ReviewRepository(jdbc);
        this.councilDecisionRepository = new CouncilDecisionRepository(jdbc);
        this.submissionClient = submissionClient; this.examGrading = examGrading;
        this.outbox = outbox;
        this.remarkWindowDays = remarkWindowDays;
        this.remarkAllowAfterFinalized = remarkAllowAfterFinalized;
    }
    /**
     * §4.1/D-06: lọc theo examId/status/reasonType, phân trang cursor
     * (limit mặc định 50, tối đa 200), review chưa đóng lên trước.
     */
    @GetMapping("/reviews") @SuppressWarnings("null") public Map<String,Object> list(
            @RequestParam(required=false) UUID examId,
            @RequestParam(required=false) String status,
            @RequestParam(required=false) String reasonType,
            @RequestParam(required=false) String cursor,
            @RequestParam(required=false) Integer limit) {
        int lim = limit == null ? 50 : Math.min(Math.max(limit, 1), 200);
        StringBuilder sql = new StringBuilder("""
            select review_id as "reviewId",submission_id as "submissionId",exam_id as "examId",
                   reason_type as "reasonType",reason,status,authorized_action as "authorizedAction",
                   opened_at as "openedAt",resolved_at as "resolvedAt"
            from review where 1=1""");
        java.util.ArrayList<Object> args = new java.util.ArrayList<>();
        if (examId != null) { sql.append(" and exam_id=?"); args.add(examId); }
        if (status != null && !status.isBlank()) { sql.append(" and status=?"); args.add(status); }
        if (reasonType != null && !reasonType.isBlank()) { sql.append(" and reason_type=?"); args.add(reasonType); }
        if (cursor != null && !cursor.isBlank()) {
            String[] c = decodeCursor(cursor);
            int grp = Integer.parseInt(c[0]);
            Timestamp openedAt = Timestamp.from(java.time.Instant.parse(c[1]));
            UUID reviewIdCursor = UUID.fromString(c[2]);
            // Thứ tự là (grp ASC, opened_at DESC, review_id DESC): các dòng sau
            // cursor là grp muộn hơn, hoặc cùng grp với opened_at/id cũ hơn.
            sql.append(" and (").append(UNCLOSED_FIRST).append(" > ? or (")
               .append(UNCLOSED_FIRST).append(" = ? and (opened_at, review_id) < (?, ?)))");
            args.add(grp);
            args.add(grp);
            args.add(openedAt);
            args.add(reviewIdCursor);
        }
        sql.append(" order by ").append(UNCLOSED_FIRST)
           .append(" asc, opened_at desc, review_id desc limit ?");
        args.add(lim + 1);
        List<Map<String, Object>> rows = jdbc.queryForList(sql.toString(), args.toArray());
        String nextCursor = null;
        if (rows.size() > lim) {
            rows = rows.subList(0, lim);
            Map<String, Object> last = rows.get(rows.size() - 1);
            int grp = "OPEN".equals(last.get("status")) || "ACTION_AUTHORIZED".equals(last.get("status")) ? 0 : 1;
            nextCursor = Base64.getUrlEncoder().withoutPadding().encodeToString(
                (grp + "|" + ((java.sql.Timestamp) last.get("openedAt")).toInstant() + "|" + last.get("reviewId")).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
        // GRADER_FLAG đến sau khi đã có review mở được lưu thành review_note,
        // không phải review thứ hai. Đưa các note này vào list projection:
        // caller render work queue không được làm mất các báo cáo sau đó.
        for (Map<String, Object> row : rows) {
            row.put("notes", notesForReview((UUID) row.get("reviewId")));
        }
        Map<String, Object> out = new java.util.HashMap<>();
        out.put("items", rows);
        out.put("nextCursor", nextCursor);
        return out;
    }

    private static String[] decodeCursor(String cursor) {
        try {
            String decoded = new String(Base64.getUrlDecoder().decode(cursor), java.nio.charset.StandardCharsets.UTF_8);
            String[] parts = decoded.split("\\|");
            if (parts.length != 3) throw new IllegalArgumentException();
            java.time.Instant.parse(parts[1]); UUID.fromString(parts[2]); Integer.parseInt(parts[0]);
            return parts;
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "INVALID_CURSOR");
        }
    }

    /**
     * §4.1 chi tiết review: đầy đủ field review, ghi chú hội đồng, grading
     * attempts (nhãn GK/CL, graderId, tổng điểm, điểm từng câu) từ grading
     * snapshot, allowedDecisions theo §3.2, và URL presigned file ANONYMIZED
     * (null khi chưa sẵn sàng/vắng mặt). Không bao giờ lộ ORIGINAL hay định
     * danh thí sinh.
     */
    @GetMapping("/reviews/{reviewId}") public Map<String,Object> detail(@PathVariable UUID reviewId) {
        Map<String,Object> review;
        try {
            review = jdbc.queryForMap("""
                select review_id as "reviewId",submission_id as "submissionId",exam_id as "examId",
                       reason_type as "reasonType",technical_code as "technicalCode",detail::text as "detail",
                       reason,status,authorized_action as "authorizedAction",
                       resolution_type as "resolutionType",previous_status as "previousStatus",
                       regrade_attempt_id as "regradeAttemptId",
                       opened_at as "openedAt",resolved_at as "resolvedAt",version
                from review where review_id=?""", reviewId);
        } catch (org.springframework.dao.EmptyResultDataAccessException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "REVIEW_NOT_FOUND");
        }
        review.put("detail", parseJson(review.get("detail")));
        review.put("notes", notesForReview(reviewId));
        review.put("attempts", gradingAttempts((UUID) review.get("submissionId")));
        Map<String, Object> access = null;
        try {
            access = submissionClient.anonymizedFileAccess((UUID) review.get("submissionId"));
        } catch (Exception ignored) { }
        review.put("anonymizedFileAccessUrl", access == null ? null : access.get("url"));
        review.put("anonymizedFileAccessExpiresAt", access == null ? null : access.get("expiresAt"));
        review.put("allowedDecisions", allowedFor(review));
        return review;
    }

    /** Note là các báo cáo gộp từ giám khảo sau đó (D-21/E-16). */
    private List<Map<String, Object>> notesForReview(UUID reviewId) {
        return jdbc.queryForList("""
            select author_id as "authorId", author_label as "authorLabel", text,
                   created_at as "createdAt"
            from review_note where review_id=? order by created_at
            """, reviewId);
    }

    /** Attempts GK/CL từ grading snapshot; trả [] khi không lấy được. */
    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> gradingAttempts(UUID submissionId) {
        try {
            Map<String, Object> snapshot = examGrading.gradingSnapshot(submissionId);
            return snapshot.get("attempts") instanceof List<?> l ? (List<Map<String, Object>>) l : List.of();
        } catch (Exception e) {
            return List.of();
        }
    }

    /** §3.2 rule 4: review sau regrade chỉ chấp nhận SET_FINAL_SCORE. */
    private static List<String> allowedFor(Map<String, Object> review) {
        if (!"OPEN".equals(review.get("status"))) return List.of();
        if (review.get("regradeAttemptId") != null) return List.of("SET_FINAL_SCORE");
        String reasonType = String.valueOf(review.get("reasonType"));
        String techCode = review.get("technicalCode") == null ? "" : String.valueOf(review.get("technicalCode"));
        return allowedDecisions(reasonType, techCode).stream().sorted().toList();
    }

    private static Object parseJson(Object json) {
        if (json == null) return null;
        try {
            return JSON.readValue(String.valueOf(json), Object.class);
        } catch (Exception e) {
            return json;
        }
    }
    /**
     * Quyết định của hội đồng (ma trận §3.2). Quyết định loại dismiss đóng
     * review ngay; loại authorized để ACTION_AUTHORIZED cho văn phòng thực
     * thi. DISMISS trên ANONYMIZATION/MASK_INSUFFICIENT cũng chạy T28 —
     * submission quay về READY_FOR_GRADING trước khi review đóng để lỗi giữa
     * chừng vẫn để review OPEN cho retry an toàn.
     */
    @PostMapping("/reviews/{reviewId}/decision")
    @Transactional
    public ResponseEntity<Map<String,Object>> decide(@PathVariable UUID reviewId, @RequestBody Map<String,Object> body,
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        String type=required(body,"decisionType");
        String reason = body.get("reason") == null ? "" : body.get("reason").toString().trim();
        if (reason.isBlank()) throw new org.springframework.web.server.ResponseStatusException(
            org.springframework.http.HttpStatus.UNPROCESSABLE_ENTITY, "REASON_REQUIRED");
        var rows = jdbc.queryForList("""
            select submission_id, reason_type, technical_code, status, regrade_attempt_id, previous_status
            from review where review_id=?""", reviewId);
        if (rows.isEmpty()) throw new org.springframework.web.server.ResponseStatusException(
            org.springframework.http.HttpStatus.NOT_FOUND, "REVIEW_NOT_FOUND");
        var review = rows.get(0);
        if (!"OPEN".equals(review.get("status"))) throw new org.springframework.web.server.ResponseStatusException(
            org.springframework.http.HttpStatus.CONFLICT, "REVIEW_ALREADY_DECIDED");
        String reasonType = String.valueOf(review.get("reason_type"));
        String techCode = review.get("technical_code") == null ? "" : String.valueOf(review.get("technical_code"));
        // §3.2 rule 4: sau khi regrade attempt được CONFIRMED (T26) chỉ còn
        // SET_FINAL_SCORE — ma trận gốc không liệt kê nó cho GRADER_FLAG nên
        // xử lý trước bước check ma trận (T16).
        if (review.get("regrade_attempt_id") != null) {
            if (!"SET_FINAL_SCORE".equals(type)) {
                throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.UNPROCESSABLE_ENTITY, "DECISION_NOT_ALLOWED");
            }
        } else if (!allowedDecisions(reasonType, techCode).contains(type)) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.UNPROCESSABLE_ENTITY, "DECISION_NOT_ALLOWED");
        }
        BigDecimal score=body.get("finalScore")==null?null:new BigDecimal(body.get("finalScore").toString());
        if ("SET_FINAL_SCORE".equals(type) && (score==null || score.signum()<0)) throw new IllegalArgumentException("finalScore is required and must be non-negative");
        UUID submissionId = (UUID) review.get("submission_id");
        // Chạy lại thao tác "restore job" cũ của Văn phòng trước khi quyết
        // định đổi review. Ở trạng thái REVIEW_REQUIRED thường đây là no-op.
        try {
            submissionClient.restoreReviewHold(submissionId);
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "REVIEW_HOLD_RESTORE_FAILED");
        }
        boolean dismiss = "DISMISS".equals(type);
        // T28 trước: đưa submission về READY_FOR_GRADING (idempotent).
        // Chỉ sau khi thành công mới đóng review — lỗi ở đây để review OPEN
        // cho hội đồng retry quyết định.
        if (dismiss && "ANONYMIZATION".equals(reasonType) && "MASK_INSUFFICIENT".equals(techCode)) {
            submissionClient.resumeGrading((UUID) review.get("submission_id"));
        }
        // T23/§9.5.3: DISMISS trên review REMARK = bác phúc khảo — giống
        // withdraw: hủy regrade chưa CONFIRMED trước (idempotent, lỗi → review
        // vẫn OPEN để retry), submission về previous_status, gỡ retention_hold.
        String remarkPrevious = null;
        String remarkCurrent = null;
        if (dismiss && "REMARK".equals(reasonType)) {
            remarkPrevious = review.get("previous_status") == null
                ? null : String.valueOf(review.get("previous_status"));
            if (remarkPrevious == null) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "INVALID_STATE");
            }
            Map<String, Object> submission;
            try {
                submission = submissionClient.submissionDetail(submissionId);
            } catch (org.springframework.web.client.HttpClientErrorException.NotFound e) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "NOT_FOUND");
            }
            remarkCurrent = String.valueOf(submission.get("status"));
            try {
                examGrading.discardRegrade(reviewId);
            } catch (Exception e) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "GRADING_UNAVAILABLE");
            }
        }
        UUID decisionId=UUID.randomUUID();
        // V5: decided_by = JWT sub; decision_source REMARK khi review là phúc khảo.
        String decisionSource = "REMARK".equals(reasonType) ? "REMARK" : "COUNCIL";
        councilDecisionRepository.insert(decisionId, reviewId, type, score, reason,
            actorIdFromJwt(authorization), decisionSource);
        if (dismiss || "SET_FINAL_SCORE".equals(type)) {
            jdbc.update("update review set status='RESOLVED',resolution_type=?,resolved_at=?,authorized_action=null,version=version+1 where review_id=?",
                type, OffsetDateTime.now(), reviewId);
        } else {
            jdbc.update("update review set status='ACTION_AUTHORIZED',authorized_action=?,version=version+1 where review_id=?",
                type, reviewId);
        }
        Map<String,Object> outcome = new java.util.HashMap<>(Map.of("decisionId",decisionId,"reviewId",reviewId,"decisionType",type,
            "status",(dismiss||"SET_FINAL_SCORE".equals(type))?"RESOLVED":"ACTION_AUTHORIZED"));
        // T23: DISMISS phúc khảo trả submission về previous_status; về FINALIZED
        // thì gỡ hold (finalized_at/retention_deadline giữ nguyên — D-15).
        if (remarkPrevious != null) {
            if ("FINALIZED".equals(remarkPrevious)) {
                jdbc.update("""
                    update final_result set retention_hold=false, retention_hold_at=null
                    where submission_id=? and is_current and retention_hold
                    """, submissionId);
            }
            outcome = statusEvent(outcome, submissionId, remarkPrevious, remarkCurrent, 100,
                "REMARK_DISMISSED", "remark-dismissed:" + reviewId);
        }
        // T16 (05-api-contracts): SET_FINAL_SCORE đóng review rồi đưa Submission
        // REVIEW_REQUIRED → COMPLETED (reasonCode REVIEW_RESOLVED). Quyết định đã
        // commit — lỗi đồng bộ trả 202 statusSync:PENDING, retry idempotent.
        if ("SET_FINAL_SCORE".equals(type)) {
            outcome = statusEvent(outcome, submissionId, "COMPLETED", "REVIEW_REQUIRED",
                100, "REVIEW_RESOLVED", "review-resolved:" + reviewId);
        }
        // Báo cáo grader bị bác thì trả lại assignment gốc để công việc chấm
        // bị gián đoạn có thể tiếp tục.
        if (dismiss && "GRADER_FLAG".equals(reasonType)) {
            outcome = statusEvent(outcome, submissionId, "GRADING", "REVIEW_REQUIRED",
                100, "REVIEW_DISMISSED", "grader-flag-dismissed:" + reviewId);
        }
        if ("PENDING".equals(outcome.get("statusSync"))) {
            return ResponseEntity.accepted().body(outcome);
        }
        return ResponseEntity.ok(outcome);
    }

    /** Ma trận quyết định  */
    private static java.util.Set<String> allowedDecisions(String reasonType, String techCode) {
        if ("ANONYMIZATION".equals(reasonType)) {
            return switch (techCode) {
                case "TEMPLATE_SIZE_MISMATCH" -> java.util.Set.of("FORCE_ANONYMIZE","REPLACE_FILE");
                case "TEMPLATE_MASK_ERROR" -> java.util.Set.of("REPROCESS","REPLACE_FILE");
                case "MASK_INSUFFICIENT" -> java.util.Set.of("REPROCESS","REPLACE_FILE","DISMISS");
                default -> java.util.Set.of();
            };
        }
        return switch (reasonType) {
            case "GRADER_FLAG" -> java.util.Set.of("DISMISS","REPLACE_FILE","REGRADE");
            case "SCORE_DIFFERENCE" -> java.util.Set.of("SET_FINAL_SCORE");
            case "REMARK" -> java.util.Set.of("DISMISS","REGRADE","SET_FINAL_SCORE");
            default -> java.util.Set.of();
        };
    }
    /**
     * Phúc khảo: EXAM_OFFICE mở review REMARK trên submission
     * COMPLETED hoặc FINALIZED. FINALIZED còn yêu cầu cửa sổ §9.5 — FinalResult
     * hiện tại còn purge được và, khi {@code app.remark.window-days} &gt; 0,
     * trong vòng N ngày kể từ lần finalize đầu — đồng thời set
     * {@code retention_hold} trong cùng transaction.Submission chuyển REVIEW_REQUIRED.
     */
    @PostMapping("/submissions/{submissionId}/remark")
    @Transactional
    public ResponseEntity<Map<String, Object>> remark(@PathVariable UUID submissionId,
            @RequestBody Map<String, Object> body,
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        String reason = body.get("reason") == null ? "" : body.get("reason").toString().trim();
        if (reason.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "REASON_REQUIRED");
        }

        Map<String, Object> submission;
        try {
            submission = submissionClient.submissionDetail(submissionId);
        } catch (org.springframework.web.client.HttpClientErrorException.NotFound e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "NOT_FOUND");
        }
        String status = String.valueOf(submission.get("status"));
        if (!"COMPLETED".equals(status) && !"FINALIZED".equals(status)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "INVALID_STATE");
        }
        UUID examId = asUuid(submission.get("examId"));

        Integer unclosed = jdbc.queryForObject("""
            select count(*) from review where submission_id=? and status in ('OPEN','ACTION_AUTHORIZED')
            """, Integer.class, submissionId);
        if (unclosed != null && unclosed > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "REVIEW_ALREADY_OPEN");
        }

        if ("FINALIZED".equals(status)) {
            if (!remarkAllowAfterFinalized) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "REMARK_WINDOW_CLOSED");
            }
            var current = jdbc.queryForList("""
                select result_id, purge_status, retention_deadline, retention_hold
                from final_result where submission_id=? and is_current
                """, submissionId);
            if (current.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "PURGED_DATA_UNAVAILABLE");
            }
            String purgeStatus = String.valueOf(current.get(0).get("purge_status"));
            if ("IN_PROGRESS".equals(purgeStatus) || "PURGED".equals(purgeStatus) || "FAILED".equals(purgeStatus)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "PURGED_DATA_UNAVAILABLE");
            }
            if (remarkWindowDays > 0) {
                var first = jdbc.queryForList("""
                    select min(finalized_at) as first_finalized_at from final_result where submission_id=?
                    """, submissionId);
                Object firstAt = first.isEmpty() ? null : first.get(0).get("first_finalized_at");
                java.time.Instant deadline = firstAt == null ? null
                    : toInstant(firstAt).plus(java.time.Duration.ofDays(remarkWindowDays));
                if (deadline == null || !java.time.Instant.now().isBefore(deadline)) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "REMARK_WINDOW_CLOSED");
                }
            }
            // §9.5.2: một update có điều kiện — 0 dòng nghĩa là scheduler đã thắng race.
            // retention_hold_at đánh dấu thời điểm bắt đầu hold (metric §9.3).
            int held = jdbc.update("""
                update final_result set retention_hold=true, retention_hold_at=now()
                where result_id=? and is_current and purge_status='PENDING'
                  and retention_deadline > now() and retention_hold=false
                """, current.get(0).get("result_id"));
            if (held == 0) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "REMARK_WINDOW_CLOSED");
            }
        }

        UUID reviewId = UUID.randomUUID();
        try {
            jdbc.update("""
                insert into review(review_id,submission_id,exam_id,reason_type,reason,status,previous_status,created_by,opened_at)
                values(?,?,?,'REMARK',?,'OPEN',?,?,now())
                """, reviewId, submissionId, examId, reason, status, actorIdFromJwt(authorization));
        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "REVIEW_ALREADY_OPEN");
        }

        Map<String, Object> outcome = new java.util.HashMap<>(Map.of(
            "reviewId", reviewId, "submissionId", submissionId, "status", "OPEN"));
        return ResponseEntity.status(HttpStatus.CREATED).body(
            statusEvent(outcome, submissionId, "REVIEW_REQUIRED", status, 100, "REMARK", "remark:" + reviewId));
    }

    /**
     * §9.5.5/T23: EXAM_OFFICE rút lại một phúc khảo. Chỉ review REMARK chưa bị
     * đóng bởi {@code SET_FINAL_SCORE} (status OPEN hoặc ACTION_AUTHORIZED —
     * REGRADE có thể đã authorized) mới rút được. Đóng review
     * {@code RESOLVED(WITHDRAWN)}, gỡ {@code retention_hold} khi quay về
     * FINALIZED, hủy phần regrade chưa CONFIRMED của review trong
     * exam-grading, và trả submission về {@code previous_status} qua outbox
     * §12 — tất cả idempotent khi replay.
     */
    @PostMapping("/reviews/{reviewId}/withdraw")
    @Transactional
    public Map<String, Object> withdraw(@PathVariable UUID reviewId) {
        var rows = jdbc.queryForList("""
            select submission_id, reason_type, status, previous_status
            from review where review_id=?
            """, reviewId);
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "REVIEW_NOT_FOUND");
        }
        var review = rows.get(0);
        String reasonType = String.valueOf(review.get("reason_type"));
        String reviewStatus = String.valueOf(review.get("status"));
        if (!"REMARK".equals(reasonType)) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "DECISION_NOT_ALLOWED");
        }
        if (!"OPEN".equals(reviewStatus) && !"ACTION_AUTHORIZED".equals(reviewStatus)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "REVIEW_ALREADY_DECIDED");
        }
        String previousStatus = review.get("previous_status") == null
            ? null : String.valueOf(review.get("previous_status"));
        if (previousStatus == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "INVALID_STATE");
        }
        UUID submissionId = (UUID) review.get("submission_id");

        // Status submission hiện tại kiêm luôn expectedStatus cho event T23
        // (REVIEW_REQUIRED, hoặc GRADING khi regrade attempt đang chạy).
        Map<String, Object> submission;
        try {
            submission = submissionClient.submissionDetail(submissionId);
        } catch (org.springframework.web.client.HttpClientErrorException.NotFound e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "NOT_FOUND");
        }
        String currentStatus = String.valueOf(submission.get("status"));

        // T23: hủy assignment/attempt regrade chưa CONFIRMED trước — call
        // idempotent nên retry sau lỗi local là an toàn.
        try {
            examGrading.discardRegrade(reviewId);
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "GRADING_UNAVAILABLE");
        }

        int closed = jdbc.update("""
            update review set status='RESOLVED', resolution_type='WITHDRAWN',
                resolved_at=now(), authorized_action=null, version=version+1
            where review_id=? and status in ('OPEN','ACTION_AUTHORIZED')
            """, reviewId);
        if (closed == 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "REVIEW_ALREADY_DECIDED");
        }

        // T23/D-15: quay về FINALIZED giữ nguyên finalized_at/retention_deadline
        // — chỉ gỡ remark hold để scheduler chạy tiếp.
        if ("FINALIZED".equals(previousStatus)) {
            jdbc.update("""
                update final_result set retention_hold=false, retention_hold_at=null
                where submission_id=? and is_current and retention_hold
                """, submissionId);
        }

        Map<String, Object> outcome = new java.util.HashMap<>(Map.of(
            "reviewId", reviewId, "submissionId", submissionId,
            "status", "RESOLVED", "resolutionType", "WITHDRAWN"));
        return statusEvent(outcome, submissionId, previousStatus, currentStatus, 100, "REMARK_WITHDRAWN",
            "withdraw:" + reviewId);
    }

    /**
     * §9.2/T20 saga chốt điểm (EO, {@code {confirm:true}}). Tính nguồn điểm
     * cuối (SET_FINAL_SCORE mới nhất của hội đồng → trung bình chấm chéo →
     * giám khảo đơn), snapshot identity + exam core vào {@code final_result},
     * rồi enqueue event status T20 — FinalResult và dòng outbox commit trong
     * một transaction nên lỗi giữa saga retry an toàn theo
     * {@code submissionId+version}. Re-finalize sau phúc khảo supersede version
     * hiện tại trong cùng transaction (D-15: retention_deadline copy từ v1,
     * không tính lại).
     */
    @PostMapping("/submissions/{submissionId}/finalize")
    @Transactional
    @SuppressWarnings("unchecked")
    public ResponseEntity<Map<String, Object>> finalize(@PathVariable UUID submissionId,
            @RequestBody Map<String, Object> body) {
        if (!Boolean.TRUE.equals(body.get("confirm"))) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "CONFIRM_REQUIRED");
        }

        Map<String, Object> submission;
        try {
            submission = submissionClient.submissionDetail(submissionId);
        } catch (org.springframework.web.client.HttpClientErrorException.NotFound e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "NOT_FOUND");
        }
        String status = String.valueOf(submission.get("status"));
        UUID examId = asUuid(submission.get("examId"));

        // E-10 idempotent replay: đã FINALIZED có kết quả hiện tại và không
        // có chu kỳ phúc khảo mới → trả snapshot hiện có, không tạo version.
        if ("FINALIZED".equals(status)) {
            var existing = currentResult(submissionId);
            if (!existing.isEmpty()) {
                return ResponseEntity.ok(resultResponse(existing.get(0)));
            }
            throw new ResponseStatusException(HttpStatus.CONFLICT, "INVALID_STATE");
        }
        if (!"COMPLETED".equals(status)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "INVALID_STATE");
        }

        Integer unclosed = jdbc.queryForObject("""
            select count(*) from review where submission_id=? and status in ('OPEN','ACTION_AUTHORIZED')
            """, Integer.class, submissionId);
        if (unclosed != null && unclosed > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "OPEN_REVIEW");
        }

        // §9.1/§9.2: phải đủ attempt CONFIRMED không phải regrade trước khi chốt.
        Map<String, Object> snapshot;
        try {
            snapshot = examGrading.gradingSnapshot(submissionId);
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "GRADING_SNAPSHOT_UNAVAILABLE");
        }
        List<Map<String, Object>> attempts = snapshot.get("attempts") instanceof List<?> l
            ? (List<Map<String, Object>>) l : List.of();
        List<Map<String, Object>> confirmed = attempts.stream()
            .filter(a -> "CONFIRMED".equals(a.get("status")) && !Boolean.TRUE.equals(a.get("isRegrade")))
            .toList();
        boolean cross = Boolean.TRUE.equals(snapshot.get("crossGradingEnabled"));
        int required = cross ? ((Number) snapshot.getOrDefault("graderCount", 1)).intValue() : 1;
        if (confirmed.size() < required) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "INSUFFICIENT_GRADING");
        }

        // Nguồn điểm: SET_FINAL_SCORE mới nhất của hội đồng thắng (§9.2);
        // decision_source là REMARK khi đến từ review REMARK.
        ScoreDecision decision = councilScore(submissionId);
        BigDecimal score;
        String decisionSource;
        if (decision != null) {
            score = decision.score;
            decisionSource = decision.source;
        } else if (cross) {
            BigDecimal sum = BigDecimal.ZERO;
            for (Map<String, Object> a : confirmed) {
                sum = sum.add(a.get("totalScore") == null
                    ? BigDecimal.ZERO : new BigDecimal(a.get("totalScore").toString()));
            }
            score = sum.divide(BigDecimal.valueOf(confirmed.size()), 2, java.math.RoundingMode.HALF_UP);
            decisionSource = "CROSS_GRADING";
        } else {
            score = confirmed.get(0).get("totalScore") == null
                ? BigDecimal.ZERO : new BigDecimal(confirmed.get(0).get("totalScore").toString());
            decisionSource = "SINGLE_GRADER";
        }

        // §9.1 rule 5 / spec 05: điểm hội đồng phải nằm trong [0, scale].
        BigDecimal scale;
        try {
            scale = new BigDecimal(String.valueOf(examGrading.examScale(examId).get("scale")));
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "EXAM_SCALE_UNAVAILABLE");
        }
        if (score.signum() < 0 || score.compareTo(scale) > 0) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "SCORE_OUT_OF_RANGE");
        }

        // Snapshot identity + exam core (FR-020/025): lưu trên dòng result để
        // export/kết quả sống sót sau khi purge dữ liệu chi tiết.
        Map<String, Object> identity;
        Map<String, Object> examCore;
        try {
            identity = submissionClient.submissionIdentity(submissionId);
            examCore = examGrading.examCore(examId);
        } catch (org.springframework.web.client.HttpClientErrorException.NotFound e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "IDENTITY_UNAVAILABLE");
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "SNAPSHOT_UNAVAILABLE");
        }

        var previous = currentResult(submissionId);
        java.time.Instant finalizedAt = java.time.Instant.now();
        UUID resultId;
        java.time.Instant retentionDeadline;
        if (previous.isEmpty()) {
            // FINALIZED lần đầu: v1 sở hữu finalized_at + retention_deadline (D-15).
            resultId = UUID.randomUUID();
            retentionDeadline = finalizedAt.plus(java.time.Duration.ofDays(365));
            jdbc.update("""
                insert into final_result(result_id,submission_id,exam_id,final_score,decision_source,
                    version,is_current,finalized_at,retention_deadline,retention_hold,purge_status,
                    candidate_id,candidate_number,candidate_name,class_name,exam_name,subject)
                values(?,?,?,?,?,1,true,?,?,false,'PENDING',?,?,?,?,?,?)
                """, resultId, submissionId, examId, score, decisionSource,
                Timestamp.from(finalizedAt), Timestamp.from(retentionDeadline),
                asUuid(identity.get("candidateId")), identity.get("candidateNumber"),
                identity.get("fullName"), identity.get("className"),
                examCore.get("name"), examCore.get("subject"));
        } else {
            // Re-finalize sau phúc khảo: supersede + insert v(n+1) trong tx này.
            // retention_deadline copy deadline v1 gốc — không tính lại.
            var cur = previous.get(0);
            resultId = UUID.randomUUID();
            retentionDeadline = toInstant(cur.get("retention_deadline"));
            int version = ((Number) cur.get("version")).intValue() + 1;
            jdbc.update("""
                update final_result set is_current=false, superseded_at=now()
                where result_id=? and is_current
                """, cur.get("result_id"));
            jdbc.update("""
                insert into final_result(result_id,submission_id,exam_id,final_score,decision_source,
                    version,is_current,finalized_at,retention_deadline,retention_hold,purge_status,
                    candidate_id,candidate_number,candidate_name,class_name,exam_name,subject)
                values(?,?,?,?,?,?,true,?,?,false,'PENDING',?,?,?,?,?,?)
                """, resultId, submissionId, examId, score, decisionSource, version,
                Timestamp.from(finalizedAt), Timestamp.from(retentionDeadline),
                asUuid(identity.get("candidateId")), identity.get("candidateNumber"),
                identity.get("fullName"), identity.get("className"),
                examCore.get("name"), examCore.get("subject"));
        }

        // T20: outbox → Submission /finalize. finalizedAt chỉ set lần finalize
        // đầu — re-finalize không được đụng Submission.finalized_at (D-15).
        Map<String, Object> payload = new java.util.HashMap<>();
        if (previous.isEmpty()) {
            payload.put("finalizedAt", finalizedAt.toString());
        }
        payload.put("retentionDeadline", retentionDeadline.toString());
        try {
            if (outbox != null) {
                outbox.enqueue(submissionId, "submission.finalize", "submission-service",
                    JSON.writeValueAsString(payload), "finalize:" + resultId);
            } else {
                submissionClient.finalizeSubmission(submissionId,
                    previous.isEmpty() ? finalizedAt : null);
            }
        } catch (Exception e) {
            Map<String, Object> pending = new java.util.HashMap<>(resultResponse(Map.of(
                "result_id", resultId, "final_score", score, "decision_source", decisionSource,
                "finalized_at", Timestamp.from(finalizedAt),
                "retention_deadline", Timestamp.from(retentionDeadline))));
            pending.put("statusSync", "PENDING");
            return ResponseEntity.status(HttpStatus.ACCEPTED).body(pending);
        }

        return ResponseEntity.ok(resultResponse(Map.of(
            "result_id", resultId, "final_score", score, "decision_source", decisionSource,
            "finalized_at", Timestamp.from(finalizedAt),
            "retention_deadline", Timestamp.from(retentionDeadline))));
    }

    private record ScoreDecision(BigDecimal score, String source) { }

    /** Quyết định SET_FINAL_SCORE mới nhất của hội đồng cho submission, nếu có. */
    private ScoreDecision councilScore(UUID submissionId) {
        var rows = jdbc.queryForList("""
            select cd.final_score, r.reason_type
            from council_decision cd join review r on r.review_id = cd.review_id
            where r.submission_id=? and cd.decision_type='SET_FINAL_SCORE'
            order by cd.decided_at desc limit 1
            """, submissionId);
        if (rows.isEmpty() || rows.get(0).get("final_score") == null) return null;
        String source = "REMARK".equals(String.valueOf(rows.get(0).get("reason_type")))
            ? "REMARK" : "COUNCIL";
        return new ScoreDecision(new BigDecimal(rows.get(0).get("final_score").toString()), source);
    }

    private List<Map<String, Object>> currentResult(UUID submissionId) {
        return jdbc.queryForList("""
            select result_id, final_score, decision_source, finalized_at, retention_deadline, version
            from final_result where submission_id=? and is_current
            """, submissionId);
    }

    private static Map<String, Object> resultResponse(Map<String, Object> row) {
        Map<String, Object> out = new java.util.HashMap<>();
        out.put("resultId", row.get("result_id"));
        out.put("finalScore", row.get("final_score"));
        out.put("decisionSource", row.get("decision_source"));
        out.put("status", "FINALIZED");
        Object fin = row.get("finalized_at");
        out.put("finalizedAt", fin instanceof Timestamp t ? t.toInstant() : fin);
        Object dl = row.get("retention_deadline");
        out.put("retentionDeadline", dl instanceof Timestamp t ? t.toInstant() : dl);
        return out;
    }

    /**
     * Spec 05/§4.1: public {@code POST /submissions/{id}/reviews} — GRADER flag
     * một submission mình được phân công. Chỉ chấp nhận {@code GRADER_FLAG}; review chưa đóng đã tồn tại thì
     * gộp lý do thành note thay vì báo lỗi. n.
     */
    @PostMapping("/submissions/{submissionId}/reviews")
    @Transactional
    public ResponseEntity<Map<String, Object>> createReview(@PathVariable UUID submissionId,
            @RequestBody Map<String, Object> body,
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        String reasonType = body.get("reasonType") == null ? "" : body.get("reasonType").toString();
        if (!"GRADER_FLAG".equals(reasonType)) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "UNSUPPORTED_REASON_TYPE");
        }
        String reason = body.get("reason") == null ? "" : body.get("reason").toString().trim();
        if (reason.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "REASON_REQUIRED");
        }
        UUID graderId = actorIdFromJwt(authorization);//lấy sub từ JWT
        if (graderId == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "RESOURCE_FORBIDDEN");
        }

        Map<String, Object> submission;
        try {
            submission = submissionClient.submissionDetail(submissionId);
        } catch (org.springframework.web.client.HttpClientErrorException.NotFound e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "NOT_FOUND");
        }
        // Spec 05 v1.2: GRADER chỉ được flag bài mình được phân công.
        if (!examGrading.assignmentCheck(submissionId, graderId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "RESOURCE_FORBIDDEN");
        }

        // Một Review chưa đóng tối đa — gộp lý do vào như một note.
        var unclosed = reviewRepository.findUnclosedBySubmission(submissionId);
        if (!unclosed.isEmpty()) {
            UUID reviewId = (UUID) unclosed.get(0).get("review_id");
            reviewRepository.addNote(UUID.randomUUID(), reviewId, graderId,
                graderLabel(submissionId, graderId), reason);
            return ResponseEntity.ok(Map.of(
                "reviewId", reviewId, "submissionId", submissionId, "merged", true));
        }

        String status = String.valueOf(submission.get("status"));
        // Bài đang chấm dở
        if (!"GRADING".equals(status)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "INVALID_STATE");
        }
        UUID examId = asUuid(submission.get("examId"));
        UUID reviewId = UUID.randomUUID();
        try {
            reviewRepository.insertGraderFlag(reviewId, submissionId, examId, reason, graderId);
        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            // Race: request khác vừa mở review — gộp note thay vì lỗi.
            var raced = reviewRepository.findUnclosedBySubmission(submissionId);
            if (raced.isEmpty()) throw e;
            UUID rid = (UUID) raced.get(0).get("review_id");
            reviewRepository.addNote(UUID.randomUUID(), rid, graderId,
                graderLabel(submissionId, graderId), reason);
            return ResponseEntity.ok(Map.of(
                "reviewId", rid, "submissionId", submissionId, "merged", true));
        }

        Map<String, Object> outcome = new java.util.HashMap<>(Map.of(
            "reviewId", reviewId, "submissionId", submissionId, "status", "OPEN"));
        return ResponseEntity.status(HttpStatus.CREATED).body(
            statusEvent(outcome, submissionId, "REVIEW_REQUIRED", "GRADING", 100, "GRADER_FLAG",
                "public-flag:" + reviewId));
    }

    /** Nhãn GK/CL của grader trên bài này (D-07); null khi không xác định được. */
    private String graderLabel(UUID submissionId, UUID graderId) {
        try {
            Map<String, Object> snapshot = examGrading.gradingSnapshot(submissionId);
            if (snapshot.get("attempts") instanceof List<?> l) {
                for (Object o : l) {
                    if (o instanceof Map<?, ?> a && graderId.toString().equals(String.valueOf(a.get("graderId")))) {
                        Object label = a.get("label");
                        return label == null ? null : label.toString();
                    }
                }
            }
        } catch (Exception ignored) { }
        return null;
    }

    /** §12: enqueue chuyển trạng thái submission; fallback sync cũ khi không có publisher. */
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
        try {
            submissionClient.changeStatus(submissionId, newStatus, expectedStatus, progress, reasonCode);
            return outcome;
        } catch (Exception e) {
            Map<String, Object> pending = new java.util.HashMap<>(outcome);
            pending.put("statusSync", "PENDING");
            return pending;
        }
    }

    private static UUID asUuid(Object value) {
        if (value == null) return null;
        return value instanceof UUID u ? u : UUID.fromString(String.valueOf(value));
    }

    private static java.time.Instant toInstant(Object value) {
        if (value instanceof java.sql.Timestamp t) return t.toInstant();
        if (value instanceof java.time.OffsetDateTime o) return o.toInstant();
        return java.time.Instant.parse(String.valueOf(value));
    }

    /** Đọc claim {@code sub} best-effort; Gateway đã verify JWT. */
    private static UUID actorIdFromJwt(String authorization) {
        try {
            if (authorization != null && authorization.startsWith("Bearer ")) {
                String[] parts = authorization.substring(7).split("\\.");
                if (parts.length >= 2) {
                    String payload = new String(
                        Base64.getUrlDecoder().decode(parts[1]), java.nio.charset.StandardCharsets.UTF_8);
                    var matcher = java.util.regex.Pattern.compile("\"sub\"\\s*:\\s*\"([^\"]+)\"").matcher(payload);
                    if (matcher.find()) {
                        return UUID.fromString(matcher.group(1));
                    }
                }
            }
        } catch (RuntimeException ignored) { }
        return null;
    }

    /** Tiện cho test — không actor JWT, unwrap response body. */
    Map<String,Object> decide(UUID reviewId, Map<String,Object> body) {
        return decide(reviewId, body, null).getBody();
    }

    @PostMapping("/reviews/{reviewId}/council-decision") @Transactional
    public ResponseEntity<Map<String,Object>> legacyDecision(@PathVariable UUID reviewId,@RequestBody Map<String,Object> body,
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        body.put("decisionType","SET_FINAL_SCORE");
        return decide(reviewId,body,authorization);
    }
    /**
     * §9.4/§9.5.6 kết quả thi: các dòng FinalResult hiện tại được enrich bằng
     * snapshot identity/exam lưu lúc finalize (field candidate, lớp, kỳ thi/môn
     * — sống sót sau purge) cộng pseudonym live cho dòng chưa purge, và
     * {@code reviewStatus=REVIEW_REQUIRED} khi đang có phúc khảo mở.
     */
    @GetMapping("/exams/{examId}/results")
    public Map<String,Object> results(@PathVariable UUID examId) {
        List<Map<String,Object>> rows = jdbc.queryForList("""
            select result_id as "resultId",submission_id as "submissionId",exam_id as "examId",
                   candidate_id as "candidateId",candidate_number as "candidateNumber",
                   candidate_name as "candidateName",class_name as "className",
                   exam_name as "examName",subject,
                   final_score as "finalScore",decision_source as "decisionSource",
                   finalized_at as "finalizedAt",retention_deadline as "retentionDeadline",
                   purge_status as "purgeStatus",version
            from final_result where exam_id=? and is_current=true order by finalized_at""", examId);

        // Pseudonym live chỉ cho dòng có dữ liệu chi tiết còn tồn tại.
        List<UUID> liveIds = rows.stream()
            .filter(r -> r.get("submissionId") != null && !"PURGED".equals(String.valueOf(r.get("purgeStatus"))))
            .map(r -> asUuid(r.get("submissionId"))).toList();
        Map<UUID, String> pseudonyms = submissionClient.pseudonymLookup(liveIds);

        // Bài đang phúc khảo hiển thị REVIEW_REQUIRED (§9.5.6/AT-G08).
        Set<UUID> reviewing = new java.util.HashSet<>();
        if (!liveIds.isEmpty()) {
            String in = String.join(",", java.util.Collections.nCopies(liveIds.size(), "?"));
            jdbc.queryForList(
                "select distinct submission_id from review where submission_id in (" + in
                    + ") and status in ('OPEN','ACTION_AUTHORIZED')",
                liveIds.toArray()).forEach(r -> reviewing.add(asUuid(r.get("submission_id"))));
        }

        List<Map<String,Object>> items = new java.util.ArrayList<>();
        for (Map<String,Object> row : rows) {
            Map<String,Object> item = new java.util.HashMap<>(row);
            UUID sid = asUuid(row.get("submissionId"));
            item.put("pseudonym", sid == null ? null : pseudonyms.get(sid));
            item.put("reviewStatus", sid != null && reviewing.contains(sid) ? "REVIEW_REQUIRED" : "FINALIZED");
            items.add(item);
        }
        return Map.of("items", items);
    }
    // §9.4 export moved to ExportController + ExportService (RESULTS_EXPORT_PLAN).
    private static String required(Map<String,Object> body,String key) { Object value=body.get(key); if(value==null||value.toString().isBlank()) throw new IllegalArgumentException(key+" is required"); return value.toString().trim(); }
}
