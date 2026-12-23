package vn.edu.examgrading.identity.controller;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

/**
 * EXAM_OFFICE-only roster boundary; PII never leaves Identity for grading
 * paths.
 */
@RestController
@RequestMapping("/api/v1/exams/{examId}/candidates")
@PreAuthorize("hasRole('EXAM_OFFICE')")
public class CandidateController {
    private final JdbcTemplate jdbc;

    public CandidateController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping
    public Map<String, Object> list(@PathVariable UUID examId, @RequestParam(required = false) String query) {
        String q = query == null ? "%" : "%" + query.trim() + "%";
        return Map.of("items", jdbc.queryForList(
                "select candidate_id as \"candidateId\",candidate_number as \"candidateNumber\",full_name as \"fullName\",class_name as \"className\",exam_variant as \"examVariant\" from candidate where exam_id=? and (candidate_number ilike ? or full_name ilike ?) order by candidate_number",
                examId, q, q));
    }

    // ---------- G4: single-candidate CRUD (spec §endpoint table) ----------

    /** POST /candidates — add one roster entry; duplicate number → 409. */
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> add(@PathVariable UUID examId, @RequestBody Map<String, Object> body) {
        String number = required(text(body, "candidateNumber"), "candidateNumber");
        String fullName = required(text(body, "fullName"), "fullName");
        String className = optional(text(body, "className"));
        String examVariant = optional(text(body, "examVariant"));
        UUID candidateId = UUID.randomUUID();
        try {
            jdbc.update(
                    "insert into candidate(candidate_id,exam_id,candidate_number,full_name,class_name,exam_variant) values(?,?,?,?,?,?)",
                    candidateId, examId, number, fullName, className, examVariant);
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "DUPLICATE_CANDIDATE_NUMBER");
        }
        return candidateProjection(examId, candidateId);
    }

    /**
     * PATCH /candidates/{cid} — merge editable fields; candidate must belong to the
     * exam.
     */
    @PatchMapping("/{candidateId}")
    public Map<String, Object> update(@PathVariable UUID examId, @PathVariable UUID candidateId,
            @RequestBody Map<String, Object> body) {
        Map<String, Object> current = findCandidate(examId, candidateId);
        String number = body.containsKey("candidateNumber")
                ? required(text(body, "candidateNumber"), "candidateNumber")
                : (String) current.get("candidateNumber");
        String fullName = body.containsKey("fullName")
                ? required(text(body, "fullName"), "fullName")
                : (String) current.get("fullName");
        String className = body.containsKey("className")
                ? optional(text(body, "className"))
                : (String) current.get("className");
        String examVariant = body.containsKey("examVariant")
                ? optional(text(body, "examVariant"))
                : (String) current.get("examVariant");
        try {
            jdbc.update(
                    "update candidate set candidate_number=?,full_name=?,class_name=?,exam_variant=? where candidate_id=? and exam_id=?",
                    number, fullName, className, examVariant, candidateId, examId);
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "DUPLICATE_CANDIDATE_NUMBER");
        }
        return candidateProjection(examId, candidateId);
    }

    /** DELETE /candidates/{cid} — blocked while any submission binding exists. */
    @DeleteMapping("/{candidateId}")
    public Map<String, Object> remove(@PathVariable UUID examId, @PathVariable UUID candidateId) {
        findCandidate(examId, candidateId);
        Integer bindings = jdbc.queryForObject(
                "select count(*) from submission_binding where exam_id=? and candidate_id=?",
                Integer.class, examId, candidateId);
        if (bindings != null && bindings > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "CANDIDATE_HAS_SUBMISSION");
        }
        jdbc.update("delete from candidate where candidate_id=? and exam_id=?", candidateId, examId);
        return Map.of("candidateId", candidateId, "deleted", true);
    }

    private Map<String, Object> findCandidate(UUID examId, UUID candidateId) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "select candidate_id as \"candidateId\",candidate_number as \"candidateNumber\",full_name as \"fullName\",class_name as \"className\",exam_variant as \"examVariant\" from candidate where candidate_id=? and exam_id=?",
                candidateId, examId);
        if (rows.isEmpty())
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "CANDIDATE_NOT_FOUND");
        return rows.getFirst();
    }

    private Map<String, Object> candidateProjection(UUID examId, UUID candidateId) {
        return findCandidate(examId, candidateId);
    }

    private static String text(Map<String, Object> body, String key) {
        Object value = body == null ? null : body.get(key);
        return value == null ? null : value.toString();
    }

    private static String optional(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> importRoster(@PathVariable UUID examId, @RequestPart("file") MultipartFile file)
            throws IOException {
        String filename = file.getOriginalFilename();
        if (file.isEmpty() || filename == null || !filename.toLowerCase(Locale.ROOT).endsWith(".csv")) {
            throw new IllegalArgumentException("file must be a non-empty CSV file");
        }
        List<CsvRecord> records = parseCsv(new String(file.getBytes(), StandardCharsets.UTF_8));
        if (records.isEmpty())
            throw new IllegalArgumentException("CSV file must include a header row");
        Map<String, Integer> columns = headerColumns(records.removeFirst().values());
        requireColumn(columns, "candidateNumber");
        requireColumn(columns, "fullName");

        int inserted = 0;
        List<Map<String, Object>> errors = new ArrayList<>();
        for (CsvRecord record : records) {
            if (record.values().stream().allMatch(value -> value.isBlank()))
                continue;
            try {
                String number = required(value(record.values(), columns, "candidateNumber"), "candidateNumber");
                String fullName = required(value(record.values(), columns, "fullName"), "fullName");
                String className = value(record.values(), columns, "className");
                String examVariant = value(record.values(), columns, "examVariant");
                jdbc.update("""
                        INSERT INTO candidate(
                            candidate_id, exam_id, candidate_number,
                            full_name, class_name, exam_variant
                        )
                        VALUES (?, ?, ?, ?, ?, ?)
                        ON CONFLICT (exam_id, candidate_number)
                        DO UPDATE SET
                            full_name = EXCLUDED.full_name,
                            class_name = EXCLUDED.class_name,
                            exam_variant = EXCLUDED.exam_variant
                        """,
                        UUID.randomUUID(),
                        examId,
                        number,
                        fullName,
                        className == null || className.isBlank() ? null : className.trim(),
                        examVariant == null || examVariant.isBlank() ? null : examVariant.trim());

                inserted++;
            } catch (DataIntegrityViolationException exception) {
                errors.add(error(record.line(), "DUPLICATE_CANDIDATE_NUMBER",
                        "candidateNumber already exists in this exam"));
            } catch (Exception exception) {
                errors.add(error(record.line(), "INVALID_ROSTER_ROW",
                        exception.getMessage() == null ? "Invalid row" : exception.getMessage()));
            }
        }
        return Map.of("inserted", inserted, "rejected", errors.size(), "errors", errors);
    }

    private static Map<String, Object> error(int row, String code, String message) {
        return Map.of("row", row, "code", code, "message", message);
    }

    private static Map<String, Integer> headerColumns(List<String> headers) {
        Map<String, Integer> columns = new LinkedHashMap<>();
        for (int index = 0; index < headers.size(); index++) {
            String header = headers.get(index).replace("\uFEFF", "").trim().replaceAll("[-_\\s]", "")
                    .toLowerCase(Locale.ROOT);
            if (header.equals("candidatenumber"))
                columns.put("candidateNumber", index);
            if (header.equals("fullname"))
                columns.put("fullName", index);
            if (header.equals("classname"))
                columns.put("className", index);
            if (header.equals("examvariant") || header.equals("made") || header.equals("examcode"))
                columns.put("examVariant", index);
        }
        return columns;
    }

    private static void requireColumn(Map<String, Integer> columns, String name) {
        if (!columns.containsKey(name))
            throw new IllegalArgumentException("CSV header must include " + name);
    }

    private static String value(List<String> row, Map<String, Integer> columns, String name) {
        Integer index = columns.get(name);
        return index == null || index >= row.size() ? null : row.get(index);
    }

    private static String required(String value, String name) {
        if (value == null || value.isBlank())
            throw new IllegalArgumentException(name + " is required");
        return value.trim();
    }

    private static List<CsvRecord> parseCsv(String content) {
        List<CsvRecord> records = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean quoted = false;
        int line = 1;
        int recordLine = 1;
        for (int index = 0; index < content.length(); index++) {
            char current = content.charAt(index);
            if (current == '"') {
                if (quoted && index + 1 < content.length() && content.charAt(index + 1) == '"') {
                    cell.append('"');
                    index++;
                } else
                    quoted = !quoted;
            } else if (current == ',' && !quoted) {
                row.add(cell.toString());
                cell.setLength(0);
            } else if ((current == '\n' || current == '\r') && !quoted) {
                if (current == '\r' && index + 1 < content.length() && content.charAt(index + 1) == '\n')
                    index++;
                row.add(cell.toString());
                records.add(new CsvRecord(recordLine, List.copyOf(row)));
                row.clear();
                cell.setLength(0);
                line++;
                recordLine = line;
            } else {
                cell.append(current);
                if (current == '\n')
                    line++;
            }
        }
        if (quoted)
            throw new IllegalArgumentException("CSV contains an unclosed quoted field");
        if (cell.length() > 0 || !row.isEmpty()) {
            row.add(cell.toString());
            records.add(new CsvRecord(recordLine, List.copyOf(row)));
        }
        return records;
    }

    private record CsvRecord(int line, List<String> values) {
    }
}
