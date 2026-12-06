package vn.edu.examgrading.resultreview.controller;

import java.util.Map;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.examgrading.resultreview.service.ExportService;

/**
 * §9.4/FR-021 export endpoint (RESULTS_EXPORT_PLAN). Separated from
 * {@link ReviewController}: assembly lives in {@link ExportService}.
 */
@RestController
@RequestMapping("/api/v1")
public class ExportController {

    private final ExportService exportService;

    public ExportController(ExportService exportService) {
        this.exportService = exportService;
    }

    @GetMapping("/exams/{examId}/results/export")
    public ResponseEntity<?> export(@PathVariable UUID examId,
            @RequestParam(defaultValue = "csv") String format) {
        String formatLower = format.toLowerCase(java.util.Locale.ROOT);
        if (!"csv".equals(formatLower) && !"xlsx".equals(formatLower)) {
            return ResponseEntity.status(422).body(Map.of(
                "code", "UNSUPPORTED_FORMAT",
                "message", "Supported formats: csv, xlsx"));
        }
        int unfinalized = exportService.countUnfinalized(examId);
        if (unfinalized > 0) {
            // Q-10: chặn export khi còn bài chưa FINALIZED.
            return ResponseEntity.status(409).body(Map.of(
                "code", "RESULTS_NOT_FINALIZED",
                "warning", "Exam still has submissions that are not FINALIZED",
                "unfinalizedCount", unfinalized));
        }
        ExportService.ExportTable table = exportService.buildTable(examId);
        if ("xlsx".equals(formatLower)) {
            return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                    "attachment; filename=results-" + examId + ".xlsx")
                .contentType(MediaType.parseMediaType(
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .cacheControl(CacheControl.noStore())
                .body(exportService.toXlsx(table));
        }
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION,
                "attachment; filename=results-" + examId + ".csv")
            .contentType(MediaType.parseMediaType("text/csv; charset=utf-8"))
            .cacheControl(CacheControl.noStore())
            .body(exportService.toCsv(table));
    }
}
