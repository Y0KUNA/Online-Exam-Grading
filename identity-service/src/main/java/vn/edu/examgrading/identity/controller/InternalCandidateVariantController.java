package vn.edu.examgrading.identity.controller;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Minimal internal projection used while creating a submission. It avoids
 * trusting an exam-variant value supplied by the browser. */
@RestController
@RequestMapping("/internal/v1/exams")
public class InternalCandidateVariantController {
    private final JdbcTemplate jdbc;
    public InternalCandidateVariantController(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @GetMapping("/{examId}/candidates/{candidateId}/variant")
    public Map<String,Object> variant(@PathVariable UUID examId, @PathVariable UUID candidateId) {
        var rows = jdbc.queryForList("select exam_variant as \"examVariant\" from candidate where exam_id=? and candidate_id=?", examId, candidateId);
        if (rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "CANDIDATE_EXAM_MISMATCH");
        Map<String,Object> result = new LinkedHashMap<>();
        result.put("examVariant", rows.getFirst().get("examVariant"));
        return result;
    }
}
