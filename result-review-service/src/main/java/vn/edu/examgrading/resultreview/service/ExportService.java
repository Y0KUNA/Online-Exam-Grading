package vn.edu.examgrading.resultreview.service;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import vn.edu.examgrading.resultreview.client.ExamGradingClient;
import vn.edu.examgrading.resultreview.client.PurgeClient;

/**
 * §9.4/FR-021 export assembly (RESULTS_EXPORT_PLAN E01): builds the dynamic
 * per-exam table — identity snapshot columns, per-grader (GKi) totals,
 * per-question scores and notes, final score/decision source/status and
 * issue notes. Detail columns (phách, điểm câu, ghi chú) come from live
 * exam-grading/submission/identity data and are blank once the submission's
 * purge_status is IN_PROGRESS or PURGED (FR-025).
 */
@Service
@SuppressWarnings("null")
public class ExportService {

    private static final Logger log = LoggerFactory.getLogger(ExportService.class);
    private static final int FEED_PAGE = 500;

    private final JdbcTemplate jdbc;
    private final PurgeClient submissionClient;
    private final ExamGradingClient examGrading;

    public ExportService(JdbcTemplate jdbc, PurgeClient submissionClient, ExamGradingClient examGrading) {
        this.jdbc = jdbc;
        this.submissionClient = submissionClient;
        this.examGrading = examGrading;
    }

    /** Q-10 guard: submissions of the exam not yet FINALIZED (paged feed). */
    public int countUnfinalized(UUID examId) {
        int count = 0;
        String cursor = null;
        do {
            Map<String, Object> page = submissionClient.listSubmissions(null, null, examId, cursor, FEED_PAGE);
            Object itemsObj = page.get("items");
            if (itemsObj instanceof List<?> items) {
                for (Object item : items) {
                    if (item instanceof Map<?, ?> m
                            && !"FINALIZED".equals(String.valueOf(m.get("status")))) {
                        count++;
                    }
                }
            }
            Object next = page.get("nextCursor");
            cursor = next instanceof String s && !s.isBlank() ? s : null;
        } while (cursor != null);
        return count;
    }

    /** Header + pre-formatted cell rows ready for CSV/XLSX rendering. */
    public record ExportTable(List<String> headers, List<List<String>> rows) { }

    public ExportTable buildTable(UUID examId) {
        List<Map<String, Object>> results = jdbc.queryForList("""
            select result_id as "resultId",submission_id as "submissionId",
                   candidate_number as "candidateNumber",candidate_name as "candidateName",
                   class_name as "className",exam_name as "examName",subject,
                   final_score as "finalScore",decision_source as "decisionSource",
                   purge_status as "purgeStatus"
            from final_result where exam_id=? and is_current=true order by finalized_at""", examId);

        // Detail columns only while purge has not started (Q-X3: FAILED keeps data).
        Set<UUID> liveSet = new java.util.HashSet<>();
        for (Map<String, Object> r : results) {
            UUID sid = asUuid(r.get("submissionId"));
            if (sid != null && isLive(r.get("purgeStatus"))) {
                liveSet.add(sid);
            }
        }
        List<UUID> liveIds = List.copyOf(liveSet);

        Map<UUID, String> pseudonyms = liveIds.isEmpty() ? Map.of()
            : submissionClient.pseudonymLookup(liveIds);

        Set<UUID> reviewing = unclosedReviews(liveIds);
        Map<UUID, String> issueNotes = issueNotes(liveIds);

        // Ordered question columns from exam-grading (E00 task 1).
        Map<String, Object> questionsRes;
        try {
            questionsRes = examGrading.examQuestions(examId);
        } catch (RuntimeException e) {
            throw new IllegalStateException("EXAM_QUESTIONS_UNAVAILABLE", e);
        }
        List<Map<String, Object>> questions = questionsRes.get("questions") instanceof List<?> l
            ? l.stream().filter(Map.class::isInstance).map(m -> castMap((Map<?, ?>) m)).toList()
            : List.of();
        // questionId -> 1-based column index (orderNo)
        Map<UUID, Integer> questionIndex = new LinkedHashMap<>();
        for (Map<String, Object> q : questions) {
            UUID qid = asUuid(q.get("questionId"));
            Object orderNo = q.get("orderNo");
            if (qid != null && orderNo instanceof Number n) {
                questionIndex.put(qid, n.intValue());
            }
        }
        int questionCount = questionIndex.values().stream().mapToInt(Integer::intValue).max().orElse(0);

        // Per-submission grader blocks: label GK{n} -> attempt data.
        Map<UUID, Map<String, GraderBlock>> graderData = new LinkedHashMap<>();
        int maxGraders = 0;
        for (UUID sid : liveIds) {
            try {
                Map<String, Object> snapshot = examGrading.gradingSnapshot(sid);
                Object attemptsObj = snapshot.get("attempts");
                if (!(attemptsObj instanceof List<?> attempts)) continue;
                Map<String, GraderBlock> blocks = new LinkedHashMap<>();
                for (Object ao : attempts) {
                    if (!(ao instanceof Map<?, ?> am)) continue;
                    Map<String, Object> attempt = castMap(am);
                    String label = String.valueOf(attempt.get("label"));
                    if (!label.startsWith("GK") || !"CONFIRMED".equals(String.valueOf(attempt.get("status")))) {
                        continue;
                    }
                    GraderBlock block = new GraderBlock();
                    block.total = attempt.get("totalScore");
                    Object qsObj = attempt.get("questionScores");
                    if (qsObj instanceof List<?> qs) {
                        for (Object qo : qs) {
                            if (!(qo instanceof Map<?, ?> qm)) continue;
                            Map<String, Object> score = castMap(qm);
                            UUID qid = asUuid(score.get("questionId"));
                            Integer idx = qid == null ? null : questionIndex.get(qid);
                            if (idx != null) {
                                block.questionScores.put(idx, score.get("score"));
                                Object note = score.get("note");
                                if (note != null && !note.toString().isBlank()) {
                                    block.notes.add(note.toString().trim());
                                }
                            }
                        }
                    }
                    blocks.put(label, block);
                    int n = label.length() > 2 ? Integer.parseInt(label.substring(2)) : 0;
                    maxGraders = Math.max(maxGraders, n);
                }
                graderData.put(sid, blocks);
            } catch (RuntimeException e) {
                log.warn("export: grading snapshot failed for submission {}: {}", sid, e.getMessage());
            }
        }

        List<String> headers = new ArrayList<>(List.of(
            "Kỳ thi", "Môn", "SBD", "Họ tên", "Lớp", "Số phách"));
        for (int g = 1; g <= maxGraders; g++) {
            String prefix = "GK" + g + "_";
            headers.add(prefix + "Tổng");
            for (int c = 1; c <= questionCount; c++) headers.add(prefix + "Câu" + c);
            headers.add(prefix + "Ghi chú");
        }
        headers.addAll(List.of("Điểm cuối", "Nguồn quyết định", "Trạng thái", "Ghi chú vấn đề"));

        List<List<String>> rows = new ArrayList<>();
        for (Map<String, Object> r : results) {
            UUID sid = asUuid(r.get("submissionId"));
            boolean live = sid != null && liveSet.contains(sid);
            Map<String, GraderBlock> blocks = live ? graderData.getOrDefault(sid, Map.of()) : Map.of();
            List<String> row = new ArrayList<>();
            row.add(str(r.get("examName")));
            row.add(str(r.get("subject")));
            row.add(str(r.get("candidateNumber")));
            row.add(str(r.get("candidateName")));
            row.add(str(r.get("className")));
            row.add(live ? str(pseudonyms.get(sid)) : "");
            for (int g = 1; g <= maxGraders; g++) {
                GraderBlock block = blocks.get("GK" + g);
                row.add(block == null ? "" : formatScore(block.total));
                for (int c = 1; c <= questionCount; c++) {
                    row.add(block == null ? "" : formatScore(block.questionScores.get(c)));
                }
                row.add(block == null ? "" : String.join(" | ", block.notes));
            }
            row.add(formatScore(r.get("finalScore")));
            row.add(str(r.get("decisionSource")));
            row.add(sid != null && reviewing.contains(sid) ? "REVIEW_REQUIRED" : "FINALIZED");
            row.add(live ? str(issueNotes.get(sid)) : "");
            rows.add(row);
        }
        return new ExportTable(headers, rows);
    }

    /** RFC 4180 CSV with UTF-8 BOM (§9.4). */
    public byte[] toCsv(ExportTable table) {
        StringBuilder sb = new StringBuilder("\uFEFF");
        appendCsvRow(sb, table.headers());
        for (List<String> row : table.rows()) appendCsvRow(sb, row);
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    /** §9.4 XLSX: SXSSF streaming workbook over the same table. */
    public byte[] toXlsx(ExportTable table) {
        try (org.apache.poi.xssf.streaming.SXSSFWorkbook wb =
                new org.apache.poi.xssf.streaming.SXSSFWorkbook(100);
             java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream()) {
            var sheet = wb.createSheet("results");
            var header = sheet.createRow(0);
            for (int c = 0; c < table.headers().size(); c++) {
                header.createCell(c).setCellValue(table.headers().get(c));
            }
            int r = 1;
            for (List<String> row : table.rows()) {
                var xrow = sheet.createRow(r++);
                for (int c = 0; c < row.size(); c++) {
                    xrow.createCell(c).setCellValue(row.get(c) == null ? "" : row.get(c));
                }
            }
            wb.write(out);
            return out.toByteArray();
        } catch (java.io.IOException e) {
            throw new IllegalStateException("XLSX_WRITE_FAILED", e);
        }
    }

    private static void appendCsvRow(StringBuilder sb, List<String> cells) {
        for (int i = 0; i < cells.size(); i++) {
            if (i > 0) sb.append(',');
            String cell = cells.get(i) == null ? "" : cells.get(i);
            if (cell.contains(",") || cell.contains("\"") || cell.contains("\n") || cell.contains("\r")) {
                sb.append('"').append(cell.replace("\"", "\"\"")).append('"');
            } else {
                sb.append(cell);
            }
        }
        sb.append("\r\n");
    }

    private static boolean isLive(Object purgeStatus) {
        String s = String.valueOf(purgeStatus);
        return !"IN_PROGRESS".equals(s) && !"PURGED".equals(s);
    }

    private Set<UUID> unclosedReviews(List<UUID> ids) {
        if (ids.isEmpty()) return Set.of();
        String in = String.join(",", java.util.Collections.nCopies(ids.size(), "?"));
        Set<UUID> out = new java.util.HashSet<>();
        jdbc.queryForList("select distinct submission_id from review where submission_id in (" + in
                + ") and status in ('OPEN','ACTION_AUTHORIZED')", ids.toArray())
            .forEach(r -> out.add(asUuid(r.get("submission_id"))));
        return out;
    }

    private Map<UUID, String> issueNotes(List<UUID> ids) {
        if (ids.isEmpty()) return Map.of();
        String in = String.join(",", java.util.Collections.nCopies(ids.size(), "?"));
        Map<UUID, String> out = new LinkedHashMap<>();
        jdbc.queryForList("""
            select r.submission_id as sid, string_agg(rn.text, ' | ' order by rn.created_at) as notes
            from review_note rn join review r on r.review_id = rn.review_id
            where r.submission_id in (""" + in + ") group by r.submission_id", ids.toArray())
            .forEach(r -> out.put(asUuid(r.get("sid")), str(r.get("notes"))));
        return out;
    }

    private static final class GraderBlock {
        Object total;
        final Map<Integer, Object> questionScores = new LinkedHashMap<>();
        final List<String> notes = new ArrayList<>();
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> castMap(Map<?, ?> m) {
        return (Map<String, Object>) m;
    }

    private static String formatScore(Object score) {
        if (score == null) return "";
        try {
            return new BigDecimal(score.toString()).setScale(2, java.math.RoundingMode.HALF_UP).toPlainString();
        } catch (NumberFormatException e) {
            return score.toString();
        }
    }

    private static String str(Object v) {
        return v == null ? "" : v.toString();
    }

    private static UUID asUuid(Object v) {
        if (v == null) return null;
        if (v instanceof UUID u) return u;
        try {
            return UUID.fromString(v.toString());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
