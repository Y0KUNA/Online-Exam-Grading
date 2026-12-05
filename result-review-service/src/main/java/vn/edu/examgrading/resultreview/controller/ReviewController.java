package vn.edu.examgrading.resultreview.controller;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.math.BigDecimal;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.examgrading.resultreview.client.SubmissionReviewClient;
import vn.edu.examgrading.resultreview.client.ExamGradingClient;
import vn.edu.examgrading.resultreview.client.IdentityExportClient;

/** Council/office review projections. Candidate identity is fetched only for the Office Excel export. */
@RestController
@RequestMapping("/api/v1")
public class ReviewController {
    private final JdbcTemplate jdbc;
    private final SubmissionReviewClient submissions;
    private final ExamGradingClient grading;
    private final IdentityExportClient identities;
    public ReviewController(JdbcTemplate jdbc, SubmissionReviewClient submissions, ExamGradingClient grading,
            IdentityExportClient identities) {
        this.jdbc = jdbc;
        this.submissions = submissions;
        this.grading = grading;
        this.identities = identities;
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
        StringBuilder sql=new StringBuilder("select r.review_id as \"reviewId\",r.submission_id as \"submissionId\",r.exam_id as \"examId\",r.reason_type as \"reasonType\",r.reason,r.status,r.opened_at as \"openedAt\",r.resolved_at as \"resolvedAt\",d.decision_type as \"decisionType\",d.final_score as \"finalScore\" from review r left join council_decision d on d.review_id=r.review_id where 1=1");
        java.util.ArrayList<Object> args=new java.util.ArrayList<>();
        if(examId!=null){ sql.append(" and r.exam_id=?"); args.add(examId); } if(status!=null&&!status.isBlank()){ sql.append(" and r.status=?"); args.add(status); } sql.append(" order by r.opened_at desc");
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
    /** Office-only Excel export: exam metadata first, then the complete roster and final scores. */
    @GetMapping("/exams/{examId}/results/export")
    public ResponseEntity<byte[]> export(@PathVariable UUID examId) {
        Map<String, Object> exam = grading.exam(examId);
        List<Map<String, Object>> candidates = identities.candidatesForExport(examId);
        List<Map<String, Object>> results = jdbc.queryForList("""
            select submission_id as "submissionId", final_score as "finalScore",
                   decision_source as "decisionSource", finalized_at as "finalizedAt"
            from final_result where exam_id=? and is_current=true order by finalized_at
            """, examId);
        Map<String, Map<String, Object>> resultBySubmission = new HashMap<>();
        for (Map<String, Object> result : results) resultBySubmission.put(String.valueOf(result.get("submissionId")), result);
        String examCode = value(exam.get("examCode"));
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=ket-qua-" + safeFilePart(examCode) + ".xlsx")
            .header(HttpHeaders.CONTENT_TYPE, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
            .body(createWorkbook(exam, candidates, resultBySubmission));
    }

    private static byte[] createWorkbook(Map<String, Object> exam, List<Map<String, Object>> candidates,
            Map<String, Map<String, Object>> resultBySubmission) {
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Kết quả kỳ thi");
            CellStyle title = style(workbook, true, 14, HorizontalAlignment.CENTER);
            CellStyle label = style(workbook, true, 11, HorizontalAlignment.LEFT);
            CellStyle header = style(workbook, true, 11, HorizontalAlignment.CENTER);
            CellStyle text = style(workbook, false, 11, HorizontalAlignment.LEFT);
            CellStyle number = style(workbook, false, 11, HorizontalAlignment.CENTER);

            sheet.addMergedRegion(new CellRangeAddress(0, 0, 0, 6));
            cell(row(sheet, 0), 0, "KẾT QUẢ KỲ THI", title);
            metadata(sheet, 2, "Mã kỳ thi", value(exam.get("examCode")), "Tên kỳ thi", value(exam.get("name")), label, text);
            metadata(sheet, 3, "Môn học", value(exam.get("subject")), "Khối lớp", value(exam.get("gradeLevel")), label, text);
            metadata(sheet, 4, "Thời gian", displayDate(exam.get("examTime")), "Thang điểm", value(exam.get("scale")), label, text);

            String[] headers = {"STT", "Số báo danh", "Họ và tên", "Lớp", "Điểm", "Nguồn điểm", "Ngày chốt điểm"};
            Row headerRow = row(sheet, 6);
            for (int column = 0; column < headers.length; column++) cell(headerRow, column, headers[column], header);
            int index = 1;
            for (Map<String, Object> candidate : candidates) {
                Map<String, Object> result = resultBySubmission.get(String.valueOf(candidate.get("submissionId")));
                Row data = row(sheet, 6 + index);
                cell(data, 0, index, number);
                cell(data, 1, value(candidate.get("candidateNumber")), text);
                cell(data, 2, value(candidate.get("fullName")), text);
                cell(data, 3, value(candidate.get("className")), text);
                cell(data, 4, result == null ? "" : result.get("finalScore"), number);
                cell(data, 5, result == null ? "Chưa chốt" : decisionSource(value(result.get("decisionSource"))), text);
                cell(data, 6, result == null ? "" : displayDate(result.get("finalizedAt")), text);
                index++;
            }
            int[] widths = {8, 18, 28, 14, 12, 24, 22};
            for (int column = 0; column < widths.length; column++) sheet.setColumnWidth(column, widths[column] * 256);
            sheet.createFreezePane(0, 7);
            workbook.write(output);
            return output.toByteArray();
        } catch (IOException exception) {
            throw new IllegalStateException("RESULT_EXPORT_FAILED", exception);
        }
    }

    private static CellStyle style(XSSFWorkbook workbook, boolean bold, int size, HorizontalAlignment alignment) {
        Font font = workbook.createFont();
        font.setBold(bold); font.setFontHeightInPoints((short) size);
        CellStyle style = workbook.createCellStyle();
        style.setFont(font); style.setAlignment(alignment); style.setVerticalAlignment(VerticalAlignment.CENTER);
        style.setBorderBottom(BorderStyle.THIN); style.setBorderTop(BorderStyle.THIN);
        style.setBorderLeft(BorderStyle.THIN); style.setBorderRight(BorderStyle.THIN);
        return style;
    }

    private static void metadata(Sheet sheet, int rowIndex, String leftLabel, String leftValue, String rightLabel,
            String rightValue, CellStyle label, CellStyle text) {
        Row row = row(sheet, rowIndex);
        cell(row, 0, leftLabel, label); cell(row, 1, leftValue, text);
        cell(row, 3, rightLabel, label); cell(row, 4, rightValue, text);
    }

    private static Row row(Sheet sheet, int index) { return sheet.createRow(index); }
    private static void cell(Row row, int column, Object value, CellStyle style) {
        Cell cell = row.createCell(column);
        if (value instanceof Number number) cell.setCellValue(number.doubleValue()); else cell.setCellValue(value == null ? "" : value.toString());
        cell.setCellStyle(style);
    }
    private static String value(Object value) { return value == null ? "" : value.toString(); }
    private static String safeFilePart(String value) { return value.isBlank() ? "ky-thi" : value.replaceAll("[^A-Za-z0-9_-]", "_"); }
    private static String decisionSource(String source) { return "COUNCIL".equals(source) ? "Hội đồng chấm thi" : "Điểm trung bình chấm độc lập"; }
    private static String displayDate(Object value) {
        if (value instanceof OffsetDateTime time) return time.atZoneSameInstant(ZoneId.of("Asia/Ho_Chi_Minh")).format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"));
        return value == null ? "" : value.toString();
    }
    private static String required(Map<String,Object> body,String key) { Object value=body.get(key); if(value==null||value.toString().isBlank()) throw new IllegalArgumentException(key+" is required"); return value.toString().trim(); }
}
