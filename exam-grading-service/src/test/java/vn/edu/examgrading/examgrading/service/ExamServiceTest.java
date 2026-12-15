package vn.edu.examgrading.examgrading.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import vn.edu.examgrading.examgrading.dto.CreateExamRequest;
import vn.edu.examgrading.examgrading.repository.JdbcExamRepository;

class ExamServiceTest {
    @Test
    void createPersistsDraftAndReturnsItsProjection() {
        JdbcExamRepository repository = mock(JdbcExamRepository.class);
        when(repository.findById(any())).thenReturn(Map.of("status", "DRAFT"));
        ExamService service = new ExamService(repository);

        Map<String, Object> created = service.create(new CreateExamRequest("Thi cuối kỳ", "Toán", "2026-12-15T08:00", "K66", BigDecimal.TEN, true, 2, BigDecimal.ONE, UUID.randomUUID()));

        verify(repository).insert(any(UUID.class), anyString(), anyString(), anyString(), any(), anyString(), any(UUID.class), any(), anyBoolean(), anyInt(), any());
        verify(repository).findById(any(UUID.class));
        assertThat(created).containsEntry("status", "DRAFT");
    }

    private static Map<String, Object> draftExam() {
        Map<String, Object> exam = new HashMap<>();
        exam.put("status", "DRAFT");
        exam.put("name", "Thi thử");
        exam.put("subject", "Toán");
        exam.put("examTime", OffsetDateTime.parse("2026-12-15T08:00+07:00"));
        exam.put("gradeLevel", "K66");
        exam.put("templateId", UUID.randomUUID());
        exam.put("scale", new BigDecimal("10"));
        exam.put("crossGradingEnabled", true);
        exam.put("graderCount", 2);
        exam.put("differenceThreshold", new BigDecimal("1"));
        return exam;
    }

    @Test
    void update_mergesFieldsOnDraft() {
        JdbcExamRepository repository = mock(JdbcExamRepository.class);
        UUID examId = UUID.randomUUID();
        when(repository.findById(examId)).thenReturn(draftExam());
        when(repository.updateDraft(eq(examId), eq("Thi chính thức"), eq("Toán"), any(), eq("K66"), any(), any(), eq(true), eq(2), any())).thenReturn(true);
        ExamService service = new ExamService(repository);

        service.update(examId, Map.of("name", "Thi chính thức"));

        verify(repository).updateDraft(eq(examId), eq("Thi chính thức"), eq("Toán"), any(), eq("K66"), any(), any(), eq(true), eq(2), any());
    }

    @Test
    void update_rejectsNonDraft() {
        JdbcExamRepository repository = mock(JdbcExamRepository.class);
        UUID examId = UUID.randomUUID();
        Map<String, Object> exam = draftExam();
        exam.put("status", "ACTIVE");
        when(repository.findById(examId)).thenReturn(exam);
        ExamService service = new ExamService(repository);

        assertThatThrownBy(() -> service.update(examId, Map.of("name", "x")))
            .isInstanceOf(ResponseStatusException.class)
            .hasMessageContaining("EXAM_NOT_DRAFT");
    }

    @Test
    void activate_succeedsWhenGuardsPass() {
        JdbcExamRepository repository = mock(JdbcExamRepository.class);
        UUID examId = UUID.randomUUID();
        when(repository.findById(examId)).thenReturn(draftExam());
        when(repository.hasActiveRubric(examId)).thenReturn(true);
        when(repository.totalMaxScore(examId)).thenReturn(new BigDecimal("10"));
        when(repository.transitionStatus(examId, "DRAFT", "ACTIVE")).thenReturn(true);
        ExamService service = new ExamService(repository);

        service.activate(examId);

        verify(repository).transitionStatus(examId, "DRAFT", "ACTIVE");
    }

    @Test
    void activate_rejectsScoreScaleMismatch() {
        JdbcExamRepository repository = mock(JdbcExamRepository.class);
        UUID examId = UUID.randomUUID();
        when(repository.findById(examId)).thenReturn(draftExam());
        when(repository.hasActiveRubric(examId)).thenReturn(true);
        when(repository.totalMaxScore(examId)).thenReturn(new BigDecimal("12"));
        ExamService service = new ExamService(repository);

        assertThatThrownBy(() -> service.activate(examId))
            .isInstanceOf(ResponseStatusException.class)
            .hasMessageContaining("SCORE_SCALE_MISMATCH");
    }

    @Test
    void activate_rejectsWithoutActiveRubric() {
        JdbcExamRepository repository = mock(JdbcExamRepository.class);
        UUID examId = UUID.randomUUID();
        when(repository.findById(examId)).thenReturn(draftExam());
        when(repository.hasActiveRubric(examId)).thenReturn(false);
        ExamService service = new ExamService(repository);

        assertThatThrownBy(() -> service.activate(examId))
            .isInstanceOf(ResponseStatusException.class)
            .hasMessageContaining("EXAM_NO_ACTIVE_RUBRIC");
    }

    @Test
    void activate_rejectsNonDraft() {
        JdbcExamRepository repository = mock(JdbcExamRepository.class);
        UUID examId = UUID.randomUUID();
        Map<String, Object> exam = draftExam();
        exam.put("status", "CLOSED");
        when(repository.findById(examId)).thenReturn(exam);
        ExamService service = new ExamService(repository);

        assertThatThrownBy(() -> service.activate(examId))
            .isInstanceOf(ResponseStatusException.class)
            .hasMessageContaining("EXAM_NOT_DRAFT");
    }

    @Test
    void close_transitionsActiveToClosed() {
        JdbcExamRepository repository = mock(JdbcExamRepository.class);
        UUID examId = UUID.randomUUID();
        Map<String, Object> exam = draftExam();
        exam.put("status", "ACTIVE");
        when(repository.findById(examId)).thenReturn(exam);
        when(repository.transitionStatus(examId, "ACTIVE", "CLOSED")).thenReturn(true);
        ExamService service = new ExamService(repository);

        service.close(examId);

        verify(repository).transitionStatus(examId, "ACTIVE", "CLOSED");
    }

    @Test
    void close_rejectsDraft() {
        JdbcExamRepository repository = mock(JdbcExamRepository.class);
        UUID examId = UUID.randomUUID();
        when(repository.findById(examId)).thenReturn(draftExam());
        ExamService service = new ExamService(repository);

        assertThatThrownBy(() -> service.close(examId))
            .isInstanceOf(ResponseStatusException.class)
            .hasMessageContaining("EXAM_NOT_ACTIVE");
    }

    // ---------- FR-002/BR-001: question criteria ----------

    private static Map<String, Object> treeBodyWithCriteria(String maxScore, List<Map<String, Object>> criteria) {
        Map<String, Object> leaf = new java.util.HashMap<>();
        leaf.put("code", "C1");
        leaf.put("content", "Câu 1");
        leaf.put("maxScore", maxScore);
        leaf.put("criteria", criteria);
        return Map.of("items", List.of(leaf));
    }

    @Test
    void replaceQuestionTree_validCriteria_insertsCriteriaRows() {
        JdbcExamRepository repository = mock(JdbcExamRepository.class);
        UUID examId = UUID.randomUUID();
        when(repository.assignmentCount(examId)).thenReturn(0);
        when(repository.findQuestions(examId)).thenReturn(List.of());
        when(repository.findCriteria(examId)).thenReturn(List.of());
        ExamService service = new ExamService(repository);

        service.replaceQuestionTree(examId, treeBodyWithCriteria("10", List.of(
            Map.of("label", "A", "maxScore", "6"),
            Map.of("label", "B", "description", "phần B", "maxScore", "4"))));

        verify(repository).updateScale(examId, new BigDecimal("10"));
        verify(repository, times(2)).insertCriterion(any(), any(), any(), any(), any(), anyInt());
    }

    @Test
    void replaceQuestionTree_criteriaSumMismatch_throws422() {
        JdbcExamRepository repository = mock(JdbcExamRepository.class);
        UUID examId = UUID.randomUUID();
        when(repository.assignmentCount(examId)).thenReturn(0);
        ExamService service = new ExamService(repository);

        assertThatThrownBy(() -> service.replaceQuestionTree(examId, treeBodyWithCriteria("10", List.of(
            Map.of("label", "A", "maxScore", "6"),
            Map.of("label", "B", "maxScore", "5")))))
            .isInstanceOf(ResponseStatusException.class)
            .hasMessageContaining("CRITERIA_SUM_MISMATCH");
        verify(repository, never()).insertCriterion(any(), any(), any(), any(), any(), anyInt());
    }

    @Test
    void replaceQuestionTree_criteriaOnNonLeafIgnored() {
        JdbcExamRepository repository = mock(JdbcExamRepository.class);
        UUID examId = UUID.randomUUID();
        when(repository.assignmentCount(examId)).thenReturn(0);
        when(repository.findQuestions(examId)).thenReturn(List.of());
        when(repository.findCriteria(examId)).thenReturn(List.of());
        ExamService service = new ExamService(repository);
        Map<String, Object> parent = new java.util.HashMap<>();
        parent.put("code", "P1");
        parent.put("content", "Phần 1");
        parent.put("criteria", List.of(Map.of("label", "x", "maxScore", "1")));
        parent.put("children", List.of(Map.of("code", "C1a", "content", "Câu 1a", "maxScore", "10")));

        service.replaceQuestionTree(examId, Map.of("items", List.of(parent)));

        verify(repository, never()).insertCriterion(any(), any(), any(), any(), any(), anyInt());
    }

    // ---------- BR-001: rubric activate scale check ----------

    private static Map<String, Object> leafQuestionRow(int orderNo, String maxScore) {
        Map<String, Object> row = new java.util.HashMap<>();
        row.put("questionId", UUID.randomUUID());
        row.put("orderNo", orderNo);
        row.put("maxScore", new BigDecimal(maxScore));
        return row;
    }

    @Test
    void activateRubric_manualCriteriaMismatch_throwsScoreScaleMismatch() {
        JdbcExamRepository repository = mock(JdbcExamRepository.class);
        UUID examId = UUID.randomUUID();
        UUID rubricId = UUID.randomUUID();
        when(repository.findRubricContent(rubricId, examId)).thenReturn(
            "{\"type\":\"MANUAL\",\"items\":[{\"questionOrder\":1,\"criteria\":[{\"label\":\"a\",\"maxScore\":3},{\"label\":\"b\",\"maxScore\":3}]}]}");
        when(repository.findQuestions(examId)).thenReturn(List.of(leafQuestionRow(1, "10")));
        ExamService service = new ExamService(repository);

        assertThatThrownBy(() -> service.activateRubric(examId, rubricId, Map.of("confirmed", true)))
            .isInstanceOf(ResponseStatusException.class)
            .hasMessageContaining("SCORE_SCALE_MISMATCH");
        verify(repository, never()).activateRubric(any(), any());
    }

    @Test
    void activateRubric_manualCriteriaMatch_activates() {
        JdbcExamRepository repository = mock(JdbcExamRepository.class);
        UUID examId = UUID.randomUUID();
        UUID rubricId = UUID.randomUUID();
        when(repository.findRubricContent(rubricId, examId)).thenReturn(
            "{\"type\":\"MANUAL\",\"items\":[{\"questionOrder\":1,\"criteria\":[{\"label\":\"a\",\"maxScore\":6},{\"label\":\"b\",\"maxScore\":4}]}]}");
        when(repository.findQuestions(examId)).thenReturn(List.of(leafQuestionRow(1, "10")));
        ExamService service = new ExamService(repository);

        Map<String, Object> result = service.activateRubric(examId, rubricId, Map.of("confirmed", true));

        assertThat(result).containsEntry("status", "ACTIVE");
        verify(repository).supersedeActiveRubrics(examId);
        verify(repository).activateRubric(rubricId, examId);
    }

    // ---------- FR-004: DOCX rubric import (G1) ----------

    private static byte[] docxBytes(String[][] rows) throws Exception {
        try (org.apache.poi.xwpf.usermodel.XWPFDocument doc = new org.apache.poi.xwpf.usermodel.XWPFDocument();
             java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream()) {
            org.apache.poi.xwpf.usermodel.XWPFTable table = doc.createTable(rows.length, rows[0].length);
            int r = 0;
            for (org.apache.poi.xwpf.usermodel.XWPFTableRow row : table.getRows()) {
                int c = 0;
                for (org.apache.poi.xwpf.usermodel.XWPFTableCell cell : row.getTableCells()) {
                    cell.setText(rows[r][c]);
                    c++;
                }
                r++;
            }
            doc.write(out);
            return out.toByteArray();
        }
    }

    private static org.springframework.mock.web.MockMultipartFile docxFile(byte[] bytes, String name) {
        return new org.springframework.mock.web.MockMultipartFile("file", name,
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document", bytes);
    }

    @Test
    void importDocxRubric_parsesTablePersistsDraftAndSuggestsScores() throws Exception {
        JdbcExamRepository repository = mock(JdbcExamRepository.class);
        UUID examId = UUID.randomUUID();
        ExamService service = new ExamService(repository);
        byte[] docx = docxBytes(new String[][]{
            {"Câu 1: Nội dung — 10 điểm", "Đạt"},
            {"Câu 2: Trình bày — 8 điểm", "Không"}});

        Map<String, Object> result = service.importDocxRubric(examId, docxFile(docx, "rubric.docx"));

        assertThat(result).containsEntry("status", "DRAFT");
        assertThat(result).containsKeys("rubricId", "table", "scoreSuggestions");
        verify(repository).insertRubric(any(), eq(examId), org.mockito.ArgumentMatchers.argThat(
            content -> content.contains("DOCX_TABLE")));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> suggestions = (List<Map<String, Object>>) result.get("scoreSuggestions");
        assertThat(suggestions).hasSize(2);
    }

    @Test
    void importDocxRubric_rejectsNonDocxWith415() {
        JdbcExamRepository repository = mock(JdbcExamRepository.class);
        ExamService service = new ExamService(repository);

        assertThatThrownBy(() -> service.importDocxRubric(UUID.randomUUID(),
                docxFile("plain text".getBytes(), "notes.txt")))
            .isInstanceOf(ResponseStatusException.class)
            .hasMessageContaining("UNSUPPORTED_MEDIA_TYPE");
        verify(repository, never()).insertRubric(any(), any(), any());
    }

    @Test
    void importDocxRubric_docxWithoutTable_throws422() throws Exception {
        JdbcExamRepository repository = mock(JdbcExamRepository.class);
        ExamService service = new ExamService(repository);
        byte[] docx;
        try (org.apache.poi.xwpf.usermodel.XWPFDocument doc = new org.apache.poi.xwpf.usermodel.XWPFDocument();
             java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream()) {
            doc.createParagraph().createRun().setText("no table");
            doc.write(out);
            docx = out.toByteArray();
        }

        assertThatThrownBy(() -> service.importDocxRubric(UUID.randomUUID(), docxFile(docx, "rubric.docx")))
            .isInstanceOf(ResponseStatusException.class)
            .hasMessageContaining("UNSUPPORTED_DOCX_TABLE");
    }
}
