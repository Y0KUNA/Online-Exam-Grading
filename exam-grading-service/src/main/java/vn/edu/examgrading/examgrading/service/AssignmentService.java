package vn.edu.examgrading.examgrading.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.fasterxml.jackson.databind.ObjectMapper;
import vn.edu.examgrading.common.outbox.JdbcOutboxPublisher;
import vn.edu.examgrading.common.api.BusinessRuleException;
import vn.edu.examgrading.examgrading.dto.BulkAssignmentRequest;
import vn.edu.examgrading.examgrading.dto.SaveQuestionScoreRequest;
import vn.edu.examgrading.examgrading.dto.SaveScoresRequest;
import vn.edu.examgrading.examgrading.dto.SingleReviewAssignmentRequest;
import vn.edu.examgrading.examgrading.client.IdentityClient;
import vn.edu.examgrading.examgrading.client.ResultClient;
import vn.edu.examgrading.examgrading.client.SubmissionClient;
import vn.edu.examgrading.examgrading.repository.AssignmentRepository;
import vn.edu.examgrading.examgrading.repository.GradingAttemptRepository;
import vn.edu.examgrading.examgrading.storage.RubricFileStorage;

/** Sở hữu dữ liệu vòng đời assignment và grading-attempt ở local. */
@Service
@SuppressWarnings("null")
public class AssignmentService {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Logger log = LoggerFactory.getLogger(AssignmentService.class);

    private final JdbcTemplate jdbc;
    private final AssignmentRepository assignmentRepository;
    private final GradingAttemptRepository attemptRepository;
    private final SubmissionClient submissions;
    private final RubricFileStorage rubricFiles;
    private final IdentityClient identity;
    private final ResultClient resultClient;
    private final JdbcOutboxPublisher outbox;
    @Autowired
    public AssignmentService(JdbcTemplate jdbc, SubmissionClient submissions, RubricFileStorage rubricFiles,
            IdentityClient identity, ResultClient resultClient, JdbcOutboxPublisher outbox) {
        this.jdbc = jdbc; this.assignmentRepository = new AssignmentRepository(jdbc);
        this.attemptRepository = new GradingAttemptRepository(jdbc);
        this.submissions = submissions; this.rubricFiles = rubricFiles;
        this.identity = identity; this.resultClient = resultClient; this.outbox = outbox;
    }
    /** Constructor tương thích cho test tập trung không dùng rubric PDF hay pseudonym. */
    public AssignmentService(JdbcTemplate jdbc, SubmissionClient submissions) { this(jdbc, submissions, null, null, null); }
    /** Constructor tương thích cho test tập trung không dùng pseudonym. */
    public AssignmentService(JdbcTemplate jdbc, SubmissionClient submissions, RubricFileStorage rubricFiles) {
        this(jdbc, submissions, rubricFiles, null, null);
    }
    /** Constructor tương thích cho test tập trung không gọi Result. */
    public AssignmentService(JdbcTemplate jdbc, SubmissionClient submissions, RubricFileStorage rubricFiles,
            IdentityClient identity) {
        this(jdbc, submissions, rubricFiles, identity, null, null);
    }
    /** Constructor tương thích cho test tập trung không dùng outbox. */
    public AssignmentService(JdbcTemplate jdbc, SubmissionClient submissions, RubricFileStorage rubricFiles,
            IdentityClient identity, ResultClient resultClient) {
        this(jdbc, submissions, rubricFiles, identity, resultClient, null);
    }

    @Transactional
    public Map<String, Object> bulkAssign(UUID examId, BulkAssignmentRequest request) {
        List<UUID> submissions = request == null || request.submissionIds() == null ? List.of() : request.submissionIds();
        List<UUID> graders = request == null || request.graderIds() == null ? List.of() : request.graderIds();
        if (submissions.isEmpty() || graders.isEmpty()) throw new IllegalArgumentException("submissionIds and graderIds are required");
        if (new HashSet<>(submissions).size() != submissions.size() || new HashSet<>(graders).size() != graders.size()) throw new IllegalArgumentException("submissionIds and graderIds must not contain duplicates");
        Map<String, Object> exam = assignmentRepository.findGradingConfiguration(examId);
        // Q-08: bulk assignment chỉ được phép khi kỳ thi đang ACTIVE.
        if (!"ACTIVE".equals(exam.get("status"))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "EXAM_NOT_ACTIVE");
        }
        int gradersPerSubmission = Boolean.TRUE.equals(exam.get("crossGradingEnabled"))
            ? ((Number) exam.get("graderCount")).intValue()
            : 1;
        // The selected pool may be larger than the number of graders required
        // for a paper. This lets the Council spread the workload across all
        // selected graders; cross-grading still keeps every paper's graders
        // distinct.
        if (graders.size() < gradersPerSubmission) {
            throw new IllegalArgumentException("GRADER_COUNT_MISMATCH");
        }
        // G3/Q-B1: khi kỳ thi đã đăng ký giám khảo, bulk assign chỉ nhận
        // thành viên registry; registry rỗng giữ pool GRADER tùy ý kiểu cũ.
        List<UUID> registered = assignmentRepository.findRegisteredGraderIds(examId);
        if (!registered.isEmpty()) {
            HashSet<UUID> allowed = new HashSet<>(registered);
            for (UUID graderId : graders) {
                if (!allowed.contains(graderId)) {
                    throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "GRADER_NOT_REGISTERED");
                }
            }
        }

        List<Map<String, Object>> created = new ArrayList<>();
        Map<UUID, UUID> variantsBySubmission = new java.util.HashMap<>();
        for (UUID submissionId : submissions) variantsBySubmission.put(submissionId, resolveAssignmentVariant(examId, submissionId));
        for (int submissionIndex = 0; submissionIndex < submissions.size(); submissionIndex++) {
            UUID submissionId = submissions.get(submissionIndex);
            for (int slot = 0; slot < gradersPerSubmission; slot++) {
                // Round-robin the selected pool. With cross grading, shifting
                // each slot guarantees distinct graders for the same paper.
                UUID graderId = graders.get((submissionIndex + slot) % graders.size());
                UUID assignmentId = assignmentRepository.restoreCancelledBulkAssignment(examId, submissionId, graderId);
                boolean restored = assignmentId != null;
                if (!restored) {
                    assignmentId = UUID.randomUUID();
                    assignmentRepository.insertBulkAssignment(assignmentId, examId, submissionId, graderId);
                }
                UUID variantId = variantsBySubmission.get(submissionId);
                if (variantId != null) assignmentRepository.setVariant(assignmentId, variantId);
                created.add(Map.of("assignmentId", assignmentId, "submissionId", submissionId,
                    "graderId", graderId, "status", "ASSIGNED", "restored", restored));
            }
        }
        // Submission sở hữu status mà Văn phòng hiển thị. §12: call status đi
        // qua outbox trong cùng transaction; không có outbox (test tập trung)
        // thì giữ call sync cũ — vốn idempotent.
        for (UUID submissionId : submissions) {
            if (outbox != null) {
                enqueueStatus(submissionId, "GRADING", null, 0, null,
                    "bulk:" + submissionId + ":" + UUID.randomUUID());
            } else {
                this.submissions.changeStatus(submissionId, "GRADING", null, 0, null);
            }
        }
        return Map.of("created", created);
    }

    /** Resolves the Submission-owned paper code when possible. Assignment is
     * deliberately not blocked for legacy uploads or a roster code that has
     * not yet been imported; those continue through the legacy rubric path. */
    private UUID resolveAssignmentVariant(UUID examId, UUID submissionId) {
        Integer currentVariantCount = jdbc.queryForObject("select count(*) from exam_variant where exam_id=? and superseded_at is null", Integer.class, examId);
        if (currentVariantCount == null || currentVariantCount == 0) return null;
        Map<String, Object> submission = submissions == null ? null : submissions.submission(submissionId);
        Object code = submission == null ? null : submission.get("examVariant");
        if (code == null || code.toString().isBlank()) return null;
        List<UUID> variants = jdbc.queryForList("select variant_id from exam_variant where exam_id=? and variant_code=? and superseded_at is null", UUID.class, examId, code.toString().trim());
        if (variants.isEmpty()) {
            log.warn("No imported variant matches assignment: examId={}, submissionId={}, examVariant={}", examId, submissionId, code);
            return null;
        }
        return variants.getFirst();
    }

    /**
     * Chỉ trả tổng điểm chấm ban đầu, ẩn danh. UI kết hợp với status submission
     * và trạng thái review; attempt regrade cố ý không đưa vào vì thuộc luồng
     * review.
     */
    public List<Map<String, Object>> councilOverview(UUID examId) {
        List<Map<String, Object>> scoreRows = jdbc.queryForList("""
            select ga.submission_id as "submissionId",
                   row_number() over (partition by ga.submission_id order by ga.assigned_at, ga.assignment_id) as "graderIndex",
                   attempt.total_score as score
            from grading_assignment ga
            left join lateral (
                select total_score
                from grading_attempt
                where assignment_id=ga.assignment_id and status='CONFIRMED' and is_regrade=false
                order by confirmed_at desc nulls last, attempt_id desc
                limit 1
            ) attempt on true
            where ga.exam_id=? and ga.review_id is null
            order by ga.submission_id, ga.assigned_at, ga.assignment_id
            """, examId);

        Map<UUID, Map<String, Object>> bySubmission = new LinkedHashMap<>();
        for (Map<String, Object> scoreRow : scoreRows) {
            UUID submissionId = (UUID) scoreRow.get("submissionId");
            @SuppressWarnings("unchecked")
            List<Object> graderScores = (List<Object>) bySubmission
                .computeIfAbsent(submissionId, id -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("submissionId", id);
                    item.put("graderScores", new ArrayList<>());
                    return item;
                }).get("graderScores");
            int graderIndex = ((Number) scoreRow.get("graderIndex")).intValue() - 1;
            while (graderScores.size() <= graderIndex) graderScores.add(null);
            graderScores.set(graderIndex, scoreRow.get("score"));
        }
        Map<UUID, BigDecimal> finalScores = resultClient == null ? null : resultClient.finalScores(examId);
        if (finalScores == null) finalScores = Map.of();
        for (Map.Entry<UUID, Map<String, Object>> entry : bySubmission.entrySet()) {
            BigDecimal finalScore = finalScores.get(entry.getKey());
            if (finalScore != null) entry.getValue().put("finalScore", finalScore);
        }
        if (identity != null && !bySubmission.isEmpty()) {
            Map<UUID, String> pseudonyms = identity.pseudonyms(new ArrayList<>(bySubmission.keySet()));
            bySubmission.forEach((submissionId, item) -> item.put("pseudonym", pseudonyms.get(submissionId)));
        }
        return new ArrayList<>(bySubmission.values());
    }

    /**
     * Assignment SINGLE_REVIEW (R00 task 7 / T15b): một giám khảo chấm lại
     * submission dưới review REGRADE đã được hội đồng authorize. Review phải
     * probe trên Result ({@code GET /internal/v1/reviews/{id}/state}) và ở
     * {@code ACTION_AUTHORIZED(REGRADE)}; assignment mang {@code review_id}
     * nên attempt của nó là {@code is_regrade} (FR-024). Idempotent tự nhiên
     * theo (submission, grader, review); sync status REVIEW_REQUIRED→GRADING
     * retry ở mỗi call cho đến khi thành công.
     */
    @Transactional
    public Map<String, Object> singleReviewAssign(UUID submissionId, SingleReviewAssignmentRequest request) {
        if (request == null || request.graderId() == null) {
            throw new IllegalArgumentException("graderId is required");
        }
        if (request.mode() != null && !"SINGLE_REVIEW".equals(request.mode())) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "INVALID_ASSIGNMENT_MODE");
        }
        UUID reviewId = request.reviewId();
        if (reviewId == null) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "REVIEW_ID_REQUIRED");
        }
        if (resultClient == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "RESULT_CLIENT_UNAVAILABLE");
        }
        Map<String, Object> state;
        try {
            state = resultClient.reviewState(reviewId);
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "REVIEW_STATE_UNAVAILABLE");
        }
        if (!"ACTION_AUTHORIZED".equals(state.get("status"))
                || !"REGRADE".equals(state.get("authorizedAction"))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "REVIEW_NOT_AUTHORIZED");
        }
        // ResultClient's HTTP implementation deserializes JSON into a raw Map,
        // so submissionId arrives as a String. Compare UUID values rather than
        // UUID.equals(String), which would reject every valid remote review.
        UUID reviewSubmissionId;
        try {
            Object reviewSubmission = state.get("submissionId");
            reviewSubmissionId = reviewSubmission instanceof UUID id
                ? id : UUID.fromString(String.valueOf(reviewSubmission));
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "REVIEW_SUBMISSION_MISMATCH");
        }
        if (!submissionId.equals(reviewSubmissionId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "REVIEW_SUBMISSION_MISMATCH");
        }

        // exam_id kế thừa từ các grading assignment trước của submission.
        List<UUID> examIds = jdbc.queryForList(
            "select distinct exam_id from grading_assignment where submission_id=?", UUID.class, submissionId);
        if (examIds.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "NO_PRIOR_GRADING");
        }
        UUID examId = examIds.getFirst();
        UUID graderId = request.graderId();

        // Điều kiện tiên quyết T15b: submission phải REVIEW_REQUIRED (hoặc đã
        // GRADING khi retry). Kiểm tra trong tx để status bất hợp lệ rollback
        // assignment thay vì commit công việc mồ côi.
        boolean needsStatusSync = false;
        if (submissions != null) {
            Map<String, Object> sub;
            try {
                sub = submissions.submission(submissionId);
            } catch (Exception e) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "SUBMISSION_UNAVAILABLE");
            }
            String status = (String) sub.get("status");
            if ("REVIEW_REQUIRED".equals(status)) {
                needsStatusSync = true;
            } else if (!"GRADING".equals(status)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "ILLEGAL_SUBMISSION_STATUS:" + status);
            }
        }

        List<Map<String, Object>> existing = jdbc.queryForList("""
            select assignment_id as "assignmentId" from grading_assignment
            where submission_id=? and grader_id=? and review_id=?
            """, submissionId, graderId, reviewId);
        UUID assignmentId;
        if (!existing.isEmpty()) {
            assignmentId = (UUID) existing.getFirst().get("assignmentId");
        } else {
            assignmentId = UUID.randomUUID();
            jdbc.update("""
                insert into grading_assignment(assignment_id,exam_id,submission_id,grader_id,status,review_id,variant_id)
                values(?,?,?,?,'ASSIGNED',?,(select variant_id from grading_assignment where submission_id=? and variant_id is not null order by assigned_at desc limit 1))
                """, assignmentId, examId, submissionId, graderId, reviewId, submissionId);
        }

        // T15b: REVIEW_REQUIRED → GRADING khi assignment regrade đã tồn tại.
        // §12: event outbox trong cùng transaction; đường cũ giữ afterCommit để
        // HTTP call không bao giờ chạy trong tx.
        if (needsStatusSync) {
            if (outbox != null) {
                enqueueStatus(submissionId, "GRADING", "REVIEW_REQUIRED", 100, null,
                    "t15b:" + reviewId + ":" + submissionId);
            } else {
                afterCommit(() -> {
                    try {
                        submissions.changeStatus(submissionId, "GRADING", "REVIEW_REQUIRED", 100, null);
                    } catch (Exception ignored) {
                        // statusSync PENDING — retry ở lần gọi SINGLE_REVIEW sau.
                    }
                });
            }
        }
        return Map.of("assignmentId", assignmentId, "submissionId", submissionId,
            "graderId", graderId, "reviewId", reviewId, "status", "ASSIGNED", "isRegrade", true);
    }

    /**
     * Bước saga replace-file (§4.4): hủy attempt DRAFT và cancel assignment
     * đang mở của submission. Bị chặn bởi ATTEMPTS_EXIST khi có attempt
     * CONFIRMED. Idempotent tự nhiên — replay không thấy công việc mở nào.
     */
    @Transactional
    public Map<String, Object> discardOpenWork(UUID submissionId) {
        Integer confirmed = jdbc.queryForObject("""
            select count(*) from grading_attempt t
            join grading_assignment ga on ga.assignment_id = t.assignment_id
            where ga.submission_id = ? and t.status = 'CONFIRMED'
            """, Integer.class, submissionId);
        if (confirmed != null && confirmed > 0) {
            throw new IllegalStateException("ATTEMPTS_EXIST");
        }
        int discarded = jdbc.update("""
            update grading_attempt set status='DISCARDED'
            where status='DRAFT' and assignment_id in (
                select assignment_id from grading_assignment where submission_id=?)
            """, submissionId);
        int cancelled = jdbc.update("""
            update grading_assignment set status='CANCELLED'
            where submission_id=? and status in ('ASSIGNED','IN_PROGRESS')
            """, submissionId);
        return Map.of("discardedAttempts", discarded, "cancelledAssignments", cancelled);
    }

    /**
     * T23 withdraw/dismiss review REMARK: cancel assignment regrade của review
     * và hủy attempt DRAFT của chúng. Attempt regrade CONFIRMED giữ lại làm
     * lịch sử (FR-024); công việc không liên quan review (GK/CL) không đụng.
     * Idempotent tự nhiên — replay không thấy gì đang mở.
     */
    @Transactional
    public Map<String, Object> discardRegrade(UUID reviewId) {
        int discarded = jdbc.update("""
            update grading_attempt set status='DISCARDED'
            where status='DRAFT' and assignment_id in (
                select assignment_id from grading_assignment where review_id=?)
            """, reviewId);
        int cancelled = jdbc.update("""
            update grading_assignment set status='CANCELLED'
            where review_id=? and status in ('ASSIGNED','IN_PROGRESS')
            """, reviewId);
        return Map.of("discardedAttempts", discarded, "cancelledAssignments", cancelled);
    }

    /**
     * G5 / §3.2: EXAM_OFFICE hủy một assignment. Chỉ ASSIGNED|IN_PROGRESS →
     * CANCELLED; lượt DRAFT của assignment → DISCARDED (truy vết, không xóa),
     * lượt CONFIRMED → 409 ATTEMPTS_EXIST (dùng DISMISS/REGRADE thay thế).
     * Không đổi trạng thái submission — bài vẫn GRADING chờ phân công lại.
     */
    @Transactional
    public Map<String, Object> cancelAssignment(UUID examId, UUID assignmentId) {
        List<Map<String, Object>> rows = jdbc.queryForList(
            "select exam_id as \"examId\", status from grading_assignment where assignment_id=?",
            assignmentId);
        if (rows.isEmpty() || !examId.equals(rows.get(0).get("examId"))) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "ASSIGNMENT_NOT_FOUND");
        }
        String status = (String) rows.get(0).get("status");
        if (!"ASSIGNED".equals(status) && !"IN_PROGRESS".equals(status)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "ASSIGNMENT_NOT_OPEN:" + status);
        }
        Integer confirmed = jdbc.queryForObject(
            "select count(*) from grading_attempt where assignment_id=? and status='CONFIRMED'",
            Integer.class, assignmentId);
        if (confirmed != null && confirmed > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "ATTEMPTS_EXIST");
        }
        int discarded = jdbc.update(
            "update grading_attempt set status='DISCARDED' where assignment_id=? and status='DRAFT'",
            assignmentId);
        jdbc.update(
            "update grading_assignment set status='CANCELLED' where assignment_id=? and status in ('ASSIGNED','IN_PROGRESS')",
            assignmentId);
        return Map.of("assignmentId", assignmentId, "status", "CANCELLED", "discardedAttempts", discarded);
    }

    public Map<String, Object> listAssignments(UUID graderId) {
        List<Map<String, Object>> items = jdbc.queryForList("select assignment_id as \"assignmentId\",exam_id as \"examId\",submission_id as \"submissionId\",grader_id as \"graderId\",status as \"assignmentStatus\",assigned_at as \"assignedAt\" from grading_assignment where grader_id=? order by assigned_at desc", graderId);
        // Submission owns the lifecycle status. Read it here as the REST
        // fallback for a grader whose SSE connection missed an event while a
        // service was restarting; assignment.status only tracks assignment work.
        for (Map<String, Object> item : items) {
            UUID submissionId = (UUID) item.get("submissionId");
            Map<String, Object> submission = submissions.submission(submissionId);
            item.put("status", submission.get("status"));
        }
        // Graders chỉ bao giờ thấy pseudonym, không bao giờ thấy định danh
        // thí sinh (E-08).
        if (identity != null && !items.isEmpty()) {
            List<UUID> submissionIds = items.stream().map(i -> (UUID) i.get("submissionId")).distinct().toList();
            Map<UUID, String> pseudonyms = identity.pseudonyms(submissionIds);
            items.forEach(i -> i.put("pseudonym", pseudonyms.get(i.get("submissionId"))));
        }
        Map<UUID, String> labels = labelsFor(items.stream().map(i -> (UUID) i.get("submissionId")).distinct().toList());
        items.forEach(i -> i.put("label", labels.get(i.get("assignmentId"))));
        return Map.of("items", items);
    }

    /**
     * Council-only projection of an exam's assignments. It intentionally exposes
     * a pseudonym instead of candidate identity, while resolving the assigned
     * grader's display name for allocation oversight.
     */
    public Map<String, Object> listExamAssignments(UUID examId) {
        List<Map<String, Object>> items = jdbc.queryForList("""
            select assignment_id as "assignmentId", submission_id as "submissionId",
                   grader_id as "graderId", status as "assignmentStatus",
                   review_id as "reviewId", assigned_at as "assignedAt"
            from grading_assignment where exam_id=?
            order by submission_id, assigned_at, assignment_id
            """, examId);
        if (items.isEmpty()) return Map.of("items", items);

        List<UUID> submissionIds = items.stream()
            .map(item -> (UUID) item.get("submissionId")).distinct().toList();
        List<UUID> graderIds = items.stream()
            .map(item -> (UUID) item.get("graderId")).distinct().toList();
        Map<UUID, String> pseudonyms = identity == null ? Map.of() : identity.pseudonyms(submissionIds);
        Map<UUID, IdentityClient.UserInfo> graders = identity == null ? Map.of() : identity.usersLookup(graderIds);
        items.forEach(item -> {
            UUID submissionId = (UUID) item.get("submissionId");
            UUID graderId = (UUID) item.get("graderId");
            IdentityClient.UserInfo grader = graders.get(graderId);
            item.put("pseudonym", pseudonyms.get(submissionId));
            item.put("graderName", grader == null ? null : grader.fullName());
        });
        return Map.of("items", items);
    }

    /**
     * Nhãn GK/CL (D-07, R00 task 11): assignment thường của một submission được
     * đánh số GK1..GKn theo assigned_at; assignment gắn review (regrade) được
     * đánh số CL1..CLn tương tự. Key theo assignmentId.
     */
    private Map<UUID, String> labelsFor(List<UUID> submissionIds) {
        if (submissionIds.isEmpty()) return Map.of();
        String placeholders = String.join(",", java.util.Collections.nCopies(submissionIds.size(), "?"));
        List<Map<String, Object>> rows = jdbc.queryForList("""
            select assignment_id as "assignmentId",
              (case when review_id is null then 'GK' else 'CL' end)
              || row_number() over (partition by submission_id, (review_id is null)
                                    order by assigned_at, assignment_id) as "label"
            from grading_assignment where submission_id in (""" + placeholders + ")",
            submissionIds.toArray());
        Map<UUID, String> labels = new java.util.HashMap<>();
        rows.forEach(r -> labels.put((UUID) r.get("assignmentId"), (String) r.get("label")));
        return labels;
    }

    @Transactional
    public Map<String, Object> startAttempt(UUID assignmentId) {
        List<Map<String, Object>> existing = attemptRepository.findByAssignment(assignmentId);
        // Công việc CANCELLED để attempt DRAFT thành DISCARDED phục vụ audit.
        // Assignment được restore phải bắt đầu attempt mới, không mở lại dòng
        // lịch sử và thừa hưởng status kết thúc của nó.
        for (int index = existing.size() - 1; index >= 0; index--) {
            Map<String, Object> attempt = existing.get(index);
            String status = String.valueOf(attempt.get("status"));
            if ("DRAFT".equals(status) || "CONFIRMED".equals(status)) {
                return attempt;
            }
        }
        // Assignment đã bị hủy không được mở attempt mới; attempt DRAFT/CONFIRMED
        // cũ vẫn trả về ở vòng lặp phía trên để xem lại.
        List<String> assignmentStatuses = jdbc.queryForList(
            "select status from grading_assignment where assignment_id=?", String.class, assignmentId);
        if (!assignmentStatuses.isEmpty() && "CANCELLED".equals(assignmentStatuses.get(0))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "ASSIGNMENT_CANCELLED");
        }
        UUID attemptId = UUID.randomUUID();
        // attempt_no tăng dần trong assignment; is_regrade khi assignment gắn
        // review_id (SINGLE_REVIEW/REGRADE); rubric_id ghim rubric ACTIVE (D-07).
        if (!attemptRepository.insertDraft(attemptId, assignmentId)) throw new IllegalArgumentException("assignment not found");
        attemptRepository.markAssignmentInProgress(assignmentId);
        Map<String, Object> attempt = attemptRepository.findSummary(attemptId);
        return attempt;
    }

    public Map<String, Object> attemptDetail(UUID attemptId) {
        Map<String, Object> attempt = jdbc.queryForMap("""
            select ga.attempt_id as \"attemptId\", ga.assignment_id as \"assignmentId\", a.exam_id as \"examId\",
                   ga.status, ga.total_score as \"totalScore\", ga.confirmed_at as \"confirmedAt\"
            from grading_attempt ga join grading_assignment a on a.assignment_id=ga.assignment_id
            where ga.attempt_id=?
            """, attemptId);
        List<Map<String, Object>> scores = jdbc.queryForList("""
            select qs.question_id as \"questionId\",
                   coalesce(eq.order_no, vq.order_no) as \"orderNo\",
                   coalesce(eq.max_score, vq.max_score) as \"maxScore\",
                   qs.score, qs.note, qs.needs_review as \"needsReview\"
            from question_score qs
            join grading_attempt ga on ga.attempt_id=qs.attempt_id
            join grading_assignment a on a.assignment_id=ga.assignment_id
            left join exam_question eq on a.variant_id is null and eq.question_id=qs.question_id
            left join exam_variant_question vq on a.variant_id is not null and vq.variant_question_id=qs.question_id
            where qs.attempt_id=? order by coalesce(eq.order_no, vq.order_no)
            """, attemptId);
        return Map.of("attempt", attempt, "scores", scores);
    }

    public Map<String, Object> attemptContext(UUID attemptId) {
        Map<String, Object> attempt = jdbc.queryForMap("""
            select ga.attempt_id as \"attemptId\", a.submission_id as \"submissionId\", a.exam_id as \"examId\",
                   a.variant_id as \"variantId\", ga.status, ga.assignment_id as \"assignmentId\"
            from grading_attempt ga join grading_assignment a on a.assignment_id=ga.assignment_id where ga.attempt_id=?
            """, attemptId);
        UUID examId = (UUID) attempt.get("examId");
        // Some assignments can predate the variant feature. Resolve their
        // Submission-owned code once and persist the resulting snapshot before
        // building the grader context; subsequent imports cannot change it.
        Map<String, Object> submissionInfo = submissions.submission((UUID) attempt.get("submissionId"));
        UUID variantId = (UUID) attempt.get("variantId");
        if (variantId == null && submissionInfo != null && submissionInfo.get("examVariant") != null
                && !String.valueOf(submissionInfo.get("examVariant")).isBlank()) {
            List<UUID> variants = jdbc.queryForList("select variant_id from exam_variant where exam_id=? and variant_code=? and superseded_at is null",
                UUID.class, examId, String.valueOf(submissionInfo.get("examVariant")));
            if (!variants.isEmpty()) {
                variantId = variants.getFirst();
                jdbc.update("update grading_assignment set variant_id=? where assignment_id=? and variant_id is null", variantId, attempt.get("assignmentId"));
            } else {
                log.warn("Grader context uses legacy structure: no imported variant for examId={}, submissionId={}, examVariant={}",
                    examId, attempt.get("submissionId"), submissionInfo.get("examVariant"));
            }
        }
        List<Map<String, Object>> questions = QuestionTree.fromRows(variantId == null
            ? jdbc.queryForList("select question_id as \"questionId\",parent_question_id as \"parentQuestionId\",item_code as \"itemCode\",order_no as \"orderNo\",content,max_score as \"maxScore\",required from exam_question where exam_id=? order by order_no", examId)
            : jdbc.queryForList("select variant_question_id as \"questionId\",parent_question_id as \"parentQuestionId\",item_code as \"itemCode\",order_no as \"orderNo\",item_code as content,max_score as \"maxScore\",true as required from exam_variant_question where variant_id=? order by order_no", variantId));
        Map<UUID, List<Map<String, Object>>> criteriaByQuestion = new java.util.LinkedHashMap<>();
        jdbc.query("""
            select c.question_id as "questionId", c.criterion_id as "criterionId", c.label,
                   c.description, c.max_score as "maxScore", c.order_no as "orderNo"
            from criterion c join exam_question q on q.question_id=c.question_id
            where q.exam_id=? order by c.order_no
            """, rs -> {
            criteriaByQuestion.computeIfAbsent((UUID) rs.getObject("questionId"), k -> new ArrayList<>())
                .add(Map.of("criterionId", rs.getObject("criterionId"), "label", rs.getString("label"),
                    "description", rs.getString("description") == null ? "" : rs.getString("description"),
                    "maxScore", rs.getBigDecimal("maxScore"), "orderNo", rs.getInt("orderNo")));
        }, examId);
        QuestionTree.attachCriteria(questions, criteriaByQuestion);
        List<Map<String, Object>> rubrics = variantId == null
            ? jdbc.queryForList("select rubric_id as \"rubricId\",version,content::text as content,file_name as \"fileName\",object_key as \"objectKey\" from rubric where exam_id=? and status='ACTIVE' order by version desc limit 1", examId)
            : jdbc.queryForList("select r.rubric_id as \"rubricId\",r.version,r.content::text as content,r.file_name as \"fileName\",r.object_key as \"objectKey\" from exam_variant v join rubric r on r.rubric_id=v.rubric_id where v.variant_id=?", variantId);
        Map<String, Object> file = submissions.anonymizedAccess((UUID) attempt.get("submissionId"));
        // Mã đề thi (exam_variant) đi kèm submission từ lúc upload; context trả ra
        // để grader/UI chọn cấu trúc (câu hỏi/rubric) tương ứng với mã đề.
        Map<String, Object> result = new java.util.LinkedHashMap<>();
        result.put("attemptId", attemptId); result.put("submissionId", attempt.get("submissionId"));
        result.put("examId", attempt.get("examId")); result.put("status", attempt.get("status"));
        if (variantId != null) result.put("variantId", variantId);
        if (submissionInfo != null && submissionInfo.get("examVariant") != null) {
            result.put("examVariant", submissionInfo.get("examVariant"));
        }
        // Trạng thái submission (không phải assignment) — FE cần để quyết định
        // hiển thị "Báo cáo vấn đề" (BE chỉ nhận GRADER_FLAG khi GRADING).
        if (submissionInfo != null && submissionInfo.get("status") != null) {
            result.put("submissionStatus", submissionInfo.get("status"));
        }
        result.put("anonymizedFileAccessUrl", file.get("url")); result.put("fileAccessExpiresAt", file.get("expiresAt")); result.put("questions", questions);
        result.put("label", labelsFor(java.util.List.of((UUID) attempt.get("submissionId")))
            .get(attempt.get("assignmentId")));
        if (identity != null) {
            result.put("pseudonym", identity.pseudonyms(java.util.List.of((UUID) attempt.get("submissionId")))
                .get(attempt.get("submissionId")));
        }
        Map<String, Object> rubric = rubrics.isEmpty() ? Map.of() : rubrics.getFirst();
        result.put("rubric", rubric);
        String objectKey = rubric.get("objectKey") == null ? null : rubric.get("objectKey").toString();
        if (rubricFiles != null && objectKey != null && !objectKey.isBlank()) {
            RubricFileStorage.AccessTicket ticket = rubricFiles.presignGet(objectKey);
            result.put("rubricPdfAccessUrl", ticket.url()); result.put("rubricFileAccessExpiresAt", ticket.expiresAt());
        }
        return result;
    }

    @Transactional
    public Map<String, Object> saveScores(UUID attemptId, SaveScoresRequest request) {
        Map<String, Object> attempt = attemptForUpdate(attemptId);
        requireDraft(attempt);
        List<SaveScoresRequest.QuestionScore> scores = request == null || request.scores() == null ? List.of() : request.scores();
        if (scores.isEmpty()) throw new IllegalArgumentException("scores are required");
        if (scores.stream().map(SaveScoresRequest.QuestionScore::questionId).anyMatch(java.util.Objects::isNull)
            || new HashSet<>(scores.stream().map(SaveScoresRequest.QuestionScore::questionId).toList()).size() != scores.size()) {
            throw new IllegalArgumentException("questionIds must be present and unique");
        }
        UUID examId = (UUID) attempt.get("examId");
        Map<UUID, BigDecimal> maximums = new java.util.HashMap<>();
        Map<UUID, String> questionLabels = new java.util.HashMap<>();
        UUID variantId = (UUID) attempt.get("variantId");
        String scoreSql = variantId == null
            ? "select q.question_id, q.item_code, q.order_no, q.max_score from exam_question q where q.exam_id=? and not exists (select 1 from exam_question child where child.parent_question_id=q.question_id)"
            : "select q.variant_question_id as question_id, q.item_code, q.order_no, q.max_score from exam_variant_question q where q.variant_id=? and not exists (select 1 from exam_variant_question child where child.parent_question_id=q.variant_question_id)";
        jdbc.query(scoreSql, rs -> {
            maximums.put((UUID) rs.getObject("question_id"), rs.getBigDecimal("max_score"));
            questionLabels.put((UUID) rs.getObject("question_id"), "Câu " + rs.getInt("order_no"));
        }, variantId == null ? examId : variantId);
        // FR-002: criterion maxScores per question, only loaded when a breakdown is submitted.
        Map<UUID, Map<UUID, BigDecimal>> criteriaMax = new java.util.HashMap<>();
        BigDecimal total = BigDecimal.ZERO;
        for (SaveScoresRequest.QuestionScore item : scores) {
            BigDecimal maximum = maximums.get(item.questionId());
            if (maximum == null) throw new IllegalArgumentException("question does not belong to this exam");
            if (item.score() == null) {
                throw new BusinessRuleException(HttpStatus.UNPROCESSABLE_ENTITY, "SCORE_OUT_OF_RANGE", Map.of(
                    "questionId", item.questionId().toString(),
                    "questionLabel", questionLabels.get(item.questionId()),
                    "maxScore", maximum));
            }
            if (item.score().signum() < 0 || item.score().compareTo(maximum) > 0) {
                throw new BusinessRuleException(HttpStatus.UNPROCESSABLE_ENTITY, "SCORE_OUT_OF_RANGE", Map.of(
                    "questionId", item.questionId().toString(),
                    "questionLabel", questionLabels.get(item.questionId()),
                    "score", item.score(),
                    "maxScore", maximum));
            }
            String criterionScoresJson = validateCriterionScores(item, criteriaMax);
            String note = blankToNull(item.note());
            boolean needsReview = Boolean.TRUE.equals(item.needsReview());
            total = total.add(item.score());
            attemptRepository.upsertQuestionScore(attemptId, item.questionId(), item.score(), note, needsReview, criterionScoresJson);
            // Q-04/ADR-018: needsReview kèm note không rỗng → Result tạo/gộp
            // Review GRADER_FLAG (T14). needsReview không note chỉ là cờ hiển thị.
            // §12: outbox event commits with the QuestionScore row.
            if (needsReview && note != null) {
                if (outbox != null) {
                    outbox.enqueue((UUID) attempt.get("submissionId"), "result.grader-flag",
                        "result-review-service", json(Map.of(
                            "graderId", attempt.get("graderId"),
                            "attemptId", attemptId,
                            "reason", note)),
                        attemptId + ":flag:" + item.questionId());
                } else if (resultClient != null) {
                    resultClient.graderFlag((UUID) attempt.get("submissionId"), (UUID) attempt.get("graderId"),
                        attemptId, item.questionId(), note);
                }
            }
        }
        total = attemptRepository.totalScore(attemptId);
        attemptRepository.updateTotal(attemptId, total);
        return Map.of("attemptId", attemptId, "status", "DRAFT", "totalScore", total, "savedCount", scores.size());
    }

    @Transactional
    public Map<String, Object> saveQuestionScore(UUID attemptId, UUID questionId, SaveQuestionScoreRequest request) {
        if (request == null) throw new IllegalArgumentException("score is required");
        Map<String, Object> result = saveScores(attemptId, new SaveScoresRequest(List.of(
            new SaveScoresRequest.QuestionScore(questionId, request.score(), request.note(), request.needsReview(),
                request.criterionScores()))));
        return Map.of("questionId", questionId, "score", request.score(), "note", blankToNull(request.note()),
            "needsReview", Boolean.TRUE.equals(request.needsReview()), "totalScore", result.get("totalScore"));
    }

    @Transactional
    public Map<String, Object> confirmAttempt(UUID attemptId) {
        Map<String, Object> attempt = attemptForUpdate(attemptId);
        if ("CONFIRMED".equals(attempt.get("status"))) {
            BigDecimal total = jdbc.queryForObject("select total_score from grading_attempt where attempt_id=?", BigDecimal.class, attemptId);
            return Map.of("attemptId", attemptId, "status", "CONFIRMED", "totalScore", total);
        }
        requireDraft(attempt);
        UUID examId = (UUID) attempt.get("examId");
        UUID variantId = (UUID) attempt.get("variantId");
        int questionCount = jdbc.queryForObject(variantId == null
            ? "select count(*) from exam_question q where q.exam_id=? and not exists (select 1 from exam_question child where child.parent_question_id=q.question_id)"
            : "select count(*) from exam_variant_question q where q.variant_id=? and not exists (select 1 from exam_variant_question child where child.parent_question_id=q.variant_question_id)", Integer.class, variantId == null ? examId : variantId);
        int scoredCount = jdbc.queryForObject("select count(*) from question_score where attempt_id=?", Integer.class, attemptId);
        if (questionCount == 0 || scoredCount != questionCount) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "MISSING_REQUIRED_SCORE");
        }
        BigDecimal total = jdbc.queryForObject("select coalesce(sum(score), 0) from question_score where attempt_id=?", BigDecimal.class, attemptId);
        jdbc.update("update grading_attempt set total_score=?,status='CONFIRMED',confirmed_at=now() where attempt_id=?", total, attemptId);
        jdbc.update("update grading_assignment set status='COMPLETED' where assignment_id=?", attempt.get("assignmentId"));
        // §9.1: exam-grading chỉ báo "attempt confirmed"; Result quyết định
        // submission → COMPLETED hay REVIEW_REQUIRED (SCORE_DIFFERENCE). §12:
        // event outbox commit nguyên tử cùng lần ghi CONFIRMED nên relay luôn
        // thấy trạng thái đã commit.
        UUID submissionId = (UUID) attempt.get("submissionId");
        if (outbox != null) {
            outbox.enqueue(submissionId, "result.attempts-confirmed", "result-review-service",
                json(Map.of("attemptId", attemptId)), attemptId.toString());
        } else if (resultClient != null) {
            afterCommit(() -> resultClient.attemptConfirmed(submissionId, attemptId));
        }
        return jdbc.queryForMap("""
            select attempt_id as \"attemptId\",status,total_score as \"totalScore\",confirmed_at as \"confirmedAt\",
                   attempt_no as \"attemptNo\",is_regrade as \"isRegrade\"
            from grading_attempt where attempt_id=?
            """, attemptId);
    }

    /** §12 outbox enqueue cho chuyển trạng thái submission. */
    private void enqueueStatus(UUID submissionId, String newStatus, String expectedStatus,
            int progress, String reasonCode, String idempotencyKey) {
        java.util.Map<String, Object> payload = new java.util.HashMap<>();
        payload.put("newStatus", newStatus);
        payload.put("progress", progress);
        if (expectedStatus != null) payload.put("expectedStatus", expectedStatus);
        if (reasonCode != null) payload.put("reasonCode", reasonCode);
        outbox.enqueue(submissionId, "submission.status", "submission-service",
            json(payload), idempotencyKey);
    }

    /**
     * FR-002: validate breakdown tiêu chí tùy chọn theo criteria của câu hỏi và
     * trả snapshot JSON của nó, hoặc null khi vắng mặt. Mọi criterionId phải
     * thuộc câu hỏi, mỗi điểm phải nằm trong max của tiêu chí, và tổng
     * breakdown phải khớp chính xác điểm câu hỏi — nếu không 422
     * {@code CRITERIA_SUM_MISMATCH}.
     */
    private String validateCriterionScores(SaveScoresRequest.QuestionScore item,
                                           Map<UUID, Map<UUID, BigDecimal>> criteriaMax) {
        List<SaveScoresRequest.CriterionScore> breakdown = item.criterionScores();
        if (breakdown == null || breakdown.isEmpty()) return null;
        Map<UUID, BigDecimal> maxByCriterion = criteriaMax.computeIfAbsent(item.questionId(), qid -> {
            Map<UUID, BigDecimal> map = new java.util.HashMap<>();
            jdbc.query("select criterion_id, max_score from criterion where question_id=?", rs -> {
                map.put((UUID) rs.getObject("criterion_id"), rs.getBigDecimal("max_score"));
            }, qid);
            return map;
        });
        if (maxByCriterion.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "CRITERIA_SUM_MISMATCH");
        }
        BigDecimal sum = BigDecimal.ZERO;
        List<Map<String, Object>> snapshot = new ArrayList<>();
        HashSet<UUID> seen = new HashSet<>();
        for (SaveScoresRequest.CriterionScore cs : breakdown) {
            if (cs == null || cs.criterionId() == null) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "CRITERIA_SUM_MISMATCH");
            }
            BigDecimal max = maxByCriterion.get(cs.criterionId());
            if (max == null || !seen.add(cs.criterionId()) || cs.score() == null
                || cs.score().signum() < 0 || cs.score().compareTo(max) > 0) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "CRITERIA_SUM_MISMATCH");
            }
            sum = sum.add(cs.score());
            snapshot.add(Map.of("criterionId", cs.criterionId().toString(), "score", cs.score()));
        }
        if (sum.compareTo(item.score()) != 0) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "CRITERIA_SUM_MISMATCH");
        }
        try {
            return JSON.writeValueAsString(snapshot);
        } catch (Exception e) {
            throw new IllegalStateException("cannot serialize criterion scores", e);
        }
    }

    private static String json(Map<String, Object> map) {
        try {
            return JSON.writeValueAsString(map);
        } catch (Exception e) {
            return "{}";
        }
    }

    private static void afterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void afterCommit() { action.run(); }
            });
        } else {
            action.run();
        }
    }

    private Map<String, Object> attemptForUpdate(UUID attemptId) {
        List<Map<String, Object>> attempts = jdbc.queryForList("""
            select ga.attempt_id as \"attemptId\", ga.assignment_id as \"assignmentId\", ga.status,
                   a.exam_id as \"examId\", a.variant_id as \"variantId\", a.submission_id as \"submissionId\", a.grader_id as \"graderId\"
            from grading_attempt ga
            join grading_assignment a on a.assignment_id=ga.assignment_id where ga.attempt_id=? for update
            """, attemptId);
        if (attempts.isEmpty()) throw new IllegalArgumentException("attempt not found");
        return attempts.getFirst();
    }

    private static void requireDraft(Map<String, Object> attempt) {
        if (!"DRAFT".equals(attempt.get("status"))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "ATTEMPT_NOT_EDITABLE");
        }
    }

    private static String blankToNull(String value) { return value == null || value.isBlank() ? null : value.trim(); }
}
