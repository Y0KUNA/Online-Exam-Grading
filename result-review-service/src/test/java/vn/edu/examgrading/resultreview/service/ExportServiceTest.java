package vn.edu.examgrading.resultreview.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.edu.examgrading.resultreview.client.ExamGradingClient;
import vn.edu.examgrading.resultreview.client.PurgeClient;

/** Unit tests for {@link ExportService} (§9.4 assembly, RESULTS_EXPORT_PLAN E01). */
@ExtendWith(MockitoExtension.class)
@SuppressWarnings("null")
class ExportServiceTest {

    @Mock private JdbcTemplate jdbc;
    @Mock private PurgeClient submissionClient;
    @Mock private ExamGradingClient examGrading;

    private ExportService service;

    @BeforeEach
    void setUp() {
        service = new ExportService(jdbc, submissionClient, examGrading);
    }

    private Map<String, Object> resultRow(UUID submissionId, String purgeStatus) {
        return Map.of(
            "resultId", UUID.randomUUID(),
            "submissionId", submissionId,
            "candidateNumber", "001",
            "candidateName", "Nguyen Van A",
            "className", "6A1",
            "examName", "Giua ky 1",
            "subject", "Toan",
            "finalScore", new BigDecimal("8.50"),
            "decisionSource", "CROSS",
            "purgeStatus", purgeStatus);
    }

    private void stubJdbc(List<Map<String, Object>> results,
            List<Map<String, Object>> openReviews, List<Map<String, Object>> notes) {
        when(jdbc.queryForList(contains("from final_result"), any(Object[].class))).thenReturn(results);
        when(jdbc.queryForList(contains("status in ('OPEN','ACTION_AUTHORIZED')"), any(Object[].class)))
            .thenReturn(openReviews);
        when(jdbc.queryForList(contains("review_note"), any(Object[].class))).thenReturn(notes);
    }

    private void stubExam(UUID examId, UUID q1, UUID q2) {
        when(examGrading.examQuestions(examId)).thenReturn(Map.of("examId", examId, "questions", List.of(
            Map.of("questionId", q1, "orderNo", 1, "itemCode", "C1", "maxScore", new BigDecimal("5")),
            Map.of("questionId", q2, "orderNo", 2, "itemCode", "C2", "maxScore", new BigDecimal("5")))));
    }

    private void stubSnapshot(UUID sid, UUID q1, UUID q2, String label, String total) {
        when(examGrading.gradingSnapshot(sid)).thenReturn(Map.of("attempts", List.of(
            Map.of("attemptId", UUID.randomUUID(), "label", label, "status", "CONFIRMED",
                "totalScore", new BigDecimal(total),
                "questionScores", List.of(
                    Map.of("questionId", q1, "score", new BigDecimal("4.5"), "note", "dung"),
                    Map.of("questionId", q2, "score", new BigDecimal("4.0"), "note", "  ")),
                "isRegrade", false))));
    }

    @Test
    void buildTable_assemblesIdentityGraderAndFinalColumns() {
        UUID examId = UUID.randomUUID();
        UUID sid = UUID.randomUUID();
        UUID q1 = UUID.randomUUID();
        UUID q2 = UUID.randomUUID();
        stubJdbc(List.of(resultRow(sid, "PENDING")), List.of(), List.of());
        stubExam(examId, q1, q2);
        stubSnapshot(sid, q1, q2, "GK1", "8.50");
        when(submissionClient.pseudonymLookup(List.of(sid))).thenReturn(Map.of(sid, "PSEU-01"));

        ExportService.ExportTable table = service.buildTable(examId);

        List<String> headers = table.headers();
        assertTrue(headers.containsAll(List.of("Kỳ thi", "Môn", "SBD", "Họ tên", "Lớp", "Số phách",
            "GK1_Tổng", "GK1_Câu1", "GK1_Câu2", "GK1_Ghi chú",
            "Điểm cuối", "Nguồn quyết định", "Trạng thái", "Ghi chú vấn đề")));
        assertEquals(1, table.rows().size());
        List<String> row = table.rows().get(0);
        assertEquals("PSEU-01", row.get(headers.indexOf("Số phách")));
        assertEquals("8.50", row.get(headers.indexOf("GK1_Tổng")));
        assertEquals("4.50", row.get(headers.indexOf("GK1_Câu1")));
        assertEquals("4.00", row.get(headers.indexOf("GK1_Câu2")));
        assertEquals("dung", row.get(headers.indexOf("GK1_Ghi chú")));
        assertEquals("8.50", row.get(headers.indexOf("Điểm cuối")));
        assertEquals("CROSS", row.get(headers.indexOf("Nguồn quyết định")));
        assertEquals("FINALIZED", row.get(headers.indexOf("Trạng thái")));
    }

    @Test
    void buildTable_twoGraders_producesGK1GK2Blocks() {
        UUID examId = UUID.randomUUID();
        UUID sid = UUID.randomUUID();
        UUID q1 = UUID.randomUUID();
        stubJdbc(List.of(resultRow(sid, "PENDING")), List.of(), List.of());
        stubExam(examId, q1, UUID.randomUUID());
        when(examGrading.gradingSnapshot(sid)).thenReturn(Map.of("attempts", List.of(
            Map.of("label", "GK1", "status", "CONFIRMED", "totalScore", new BigDecimal("7"),
                "questionScores", List.of(), "isRegrade", false),
            Map.of("label", "GK2", "status", "CONFIRMED", "totalScore", new BigDecimal("9"),
                "questionScores", List.of(), "isRegrade", false),
            // CL regrade attempt must be excluded from export columns
            Map.of("label", "CL1", "status", "CONFIRMED", "totalScore", new BigDecimal("10"),
                "questionScores", List.of(), "isRegrade", true))));
        when(submissionClient.pseudonymLookup(anyList())).thenReturn(Map.of());

        ExportService.ExportTable table = service.buildTable(examId);

        List<String> headers = table.headers();
        assertTrue(headers.contains("GK2_Tổng"));
        assertFalse(headers.stream().anyMatch(h -> h.startsWith("CL")));
        List<String> row = table.rows().get(0);
        assertEquals("7.00", row.get(headers.indexOf("GK1_Tổng")));
        assertEquals("9.00", row.get(headers.indexOf("GK2_Tổng")));
    }

    @Test
    void buildTable_purgedRow_blanksDetailColumns() {
        UUID examId = UUID.randomUUID();
        UUID sid = UUID.randomUUID();
        // liveIds rỗng → review/issue-notes queries không chạy, chỉ stub final_result.
        when(jdbc.queryForList(contains("from final_result"), any(Object[].class)))
            .thenReturn(List.of(resultRow(sid, "PURGED")));
        stubExam(examId, UUID.randomUUID(), UUID.randomUUID());

        ExportService.ExportTable table = service.buildTable(examId);

        // examQuestions is still needed for headers; grading detail is not fetched.
        verify(examGrading, never()).gradingSnapshot(any());
        verify(submissionClient, never()).pseudonymLookup(anyList());
        List<String> row = table.rows().get(0);
        List<String> headers = table.headers();
        assertEquals("", row.get(headers.indexOf("Số phách")));
        assertEquals("8.50", row.get(headers.indexOf("Điểm cuối")));
    }

    @Test
    void buildTable_openReview_marksReviewRequiredAndNotes() {
        UUID examId = UUID.randomUUID();
        UUID sid = UUID.randomUUID();
        stubJdbc(List.of(resultRow(sid, "PENDING")),
            List.of(Map.of("submission_id", sid)),
            List.of(Map.of("sid", sid, "notes", "sai ten")));
        stubExam(examId, UUID.randomUUID(), UUID.randomUUID());
        when(examGrading.gradingSnapshot(sid)).thenReturn(Map.of("attempts", List.of()));
        when(submissionClient.pseudonymLookup(anyList())).thenReturn(Map.of());

        ExportService.ExportTable table = service.buildTable(examId);

        List<String> row = table.rows().get(0);
        List<String> headers = table.headers();
        assertEquals("REVIEW_REQUIRED", row.get(headers.indexOf("Trạng thái")));
        assertEquals("sai ten", row.get(headers.indexOf("Ghi chú vấn đề")));
    }

    @Test
    void countUnfinalized_pagesAndCountsNonFinalized() {
        UUID examId = UUID.randomUUID();
        Map<String, Object> page1 = Map.of("items", List.of(
            Map.of("submissionId", UUID.randomUUID(), "status", "FINALIZED"),
            Map.of("submissionId", UUID.randomUUID(), "status", "COMPLETED")),
            "nextCursor", "c2");
        Map<String, Object> page2 = Map.of("items", List.of(
            Map.of("submissionId", UUID.randomUUID(), "status", "GRADING")),
            "nextCursor", "");
        when(submissionClient.listSubmissions(isNull(), isNull(), eq(examId), isNull(), eq(500)))
            .thenReturn(page1);
        when(submissionClient.listSubmissions(isNull(), isNull(), eq(examId), eq("c2"), eq(500)))
            .thenReturn(page2);

        assertEquals(2, service.countUnfinalized(examId));
    }

    @Test
    void toCsv_writesBomEscapesAndCrlf() {
        ExportService.ExportTable table = new ExportService.ExportTable(
            List.of("A", "B"),
            List.of(List.of("x,y", "he said \"hi\""), List.of("plain", "line1\nline2")));

        String csv = new String(service.toCsv(table), StandardCharsets.UTF_8);

        assertTrue(csv.startsWith("\uFEFF"));
        assertTrue(csv.contains("\"x,y\",\"he said \"\"hi\"\"\""));
        assertTrue(csv.contains("\"line1\nline2\""));
        assertTrue(csv.endsWith("\r\n"));
    }

    @Test
    void toXlsx_writesReadableWorkbook() throws Exception {
        ExportService.ExportTable table = new ExportService.ExportTable(
            List.of("H1", "H2"),
            List.of(List.of("a", "b"), List.of("c", "d")));

        byte[] bytes = service.toXlsx(table);

        try (org.apache.poi.xssf.usermodel.XSSFWorkbook wb =
                new org.apache.poi.xssf.usermodel.XSSFWorkbook(
                    new java.io.ByteArrayInputStream(bytes))) {
            var sheet = wb.getSheetAt(0);
            assertEquals("H1", sheet.getRow(0).getCell(0).getStringCellValue());
            assertEquals("b", sheet.getRow(1).getCell(1).getStringCellValue());
            assertEquals("d", sheet.getRow(2).getCell(1).getStringCellValue());
        }
    }
}
