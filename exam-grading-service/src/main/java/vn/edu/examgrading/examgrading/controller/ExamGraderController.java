package vn.edu.examgrading.examgrading.controller;

import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.examgrading.examgrading.service.GraderRegistryService;

/** G3: per-exam grader registry — EXAM_OFFICE manages, GRADER/COUNCIL read via gateway rules. */
@RestController
@RequestMapping("/api/v1/exams/{examId}/graders")
public class ExamGraderController {
    private final GraderRegistryService registry;

    public ExamGraderController(GraderRegistryService registry) { this.registry = registry; }

    @GetMapping
    public Map<String, Object> list(@PathVariable UUID examId) { return registry.list(examId); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> add(@PathVariable UUID examId, @RequestBody Map<String, Object> body,
            @RequestHeader(value = "X-User-Id", required = false) String actorId) {
        return registry.add(examId, body, parseUuid(actorId));
    }

    @DeleteMapping("/{userId}")
    public Map<String, Object> remove(@PathVariable UUID examId, @PathVariable UUID userId) {
        return registry.remove(examId, userId);
    }

    private static UUID parseUuid(String value) {
        try { return value == null ? null : UUID.fromString(value); }
        catch (IllegalArgumentException e) { return null; }
    }
}
