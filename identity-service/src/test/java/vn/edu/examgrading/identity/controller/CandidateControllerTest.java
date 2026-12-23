package vn.edu.examgrading.identity.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

/** G4: single-candidate CRUD — add/update/delete with binding-aware delete guard. */
@ExtendWith(MockitoExtension.class)
@SuppressWarnings("null")
class CandidateControllerTest {

    @Mock private JdbcTemplate jdbc;

    private CandidateController controller;
    private final UUID examId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        controller = new CandidateController(jdbc);
    }

    private Map<String, Object> candidateRow(UUID candidateId) {
        return Map.of("candidateId", candidateId, "candidateNumber", "001",
            "fullName", "Nguyen Van A", "className", "K66");
    }

    // findCandidate: queryForList(sql, candidateId, examId)
    private org.mockito.stubbing.OngoingStubbing<List<Map<String, Object>>> stubFindCandidate(
            List<Map<String, Object>> rows) {
        return when(jdbc.queryForList(contains("from candidate where candidate_id=? and exam_id=?"), any(Object.class), any(Object.class)))
            .thenReturn(rows);
    }

    @Test
    void add_insertsAndReturnsProjection() {
        UUID candidateId = UUID.randomUUID();
        when(jdbc.queryForList(contains("from candidate where candidate_id=? and exam_id=?"), any(Object.class), any(Object.class)))
            .thenReturn(List.of(candidateRow(candidateId)));

        Map<String, Object> result = controller.add(examId,
            Map.of("candidateNumber", "001", "fullName", "Nguyen Van A", "className", "K66"));

        verify(jdbc).update(startsWith("insert into candidate"), any(), any(), any(), any(), any(), any());
        assertEquals(candidateId, result.get("candidateId"));
    }

    @Test
    void add_duplicateNumber_throws409() {
        doThrow(new DataIntegrityViolationException("dup"))
            .when(jdbc).update(startsWith("insert into candidate"), any(), any(), any(), any(), any(), any());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> controller.add(examId, Map.of("candidateNumber", "001", "fullName", "A")));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("DUPLICATE_CANDIDATE_NUMBER", ex.getReason());
    }

    @Test
    void update_mergesFields() {
        UUID candidateId = UUID.randomUUID();
        stubFindCandidate(List.of(candidateRow(candidateId)))
            .thenReturn(List.of(Map.of("candidateId", candidateId, "candidateNumber", "002",
                "fullName", "Nguyen Van A", "className", "K66")));

        Map<String, Object> result = controller.update(examId, candidateId,
            Map.of("candidateNumber", "002"));

        verify(jdbc).update(startsWith("update candidate set"), any(), any(), any(), any(), any(), any());
        assertEquals("002", result.get("candidateNumber"));
    }

    @Test
    void update_missingCandidate_throws404() {
        stubFindCandidate(List.of());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> controller.update(examId, UUID.randomUUID(), Map.of("fullName", "B")));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    @Test
    void remove_withoutBinding_deletes() {
        UUID candidateId = UUID.randomUUID();
        stubFindCandidate(List.of(candidateRow(candidateId)));
        when(jdbc.queryForObject(contains("submission_binding"), eq(Integer.class), any(Object.class), any(Object.class)))
            .thenReturn(0);

        Map<String, Object> result = controller.remove(examId, candidateId);

        verify(jdbc).update(startsWith("delete from candidate"), any(Object.class), any(Object.class));
        assertEquals(true, result.get("deleted"));
    }

    @Test
    void remove_withBinding_throws409() {
        UUID candidateId = UUID.randomUUID();
        stubFindCandidate(List.of(candidateRow(candidateId)));
        when(jdbc.queryForObject(contains("submission_binding"), eq(Integer.class), any(Object.class), any(Object.class)))
            .thenReturn(1);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> controller.remove(examId, candidateId));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("CANDIDATE_HAS_SUBMISSION", ex.getReason());
        verify(jdbc, never()).update(startsWith("delete from candidate"), any(Object.class), any(Object.class));
    }

    @Test
    void remove_missingCandidate_throws404() {
        stubFindCandidate(List.of());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> controller.remove(examId, UUID.randomUUID()));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }
}
