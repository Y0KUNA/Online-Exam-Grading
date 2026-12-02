package vn.edu.examgrading.examgrading.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import vn.edu.examgrading.examgrading.client.IdentityClient;
import vn.edu.examgrading.examgrading.repository.JdbcExamRepository;

class GraderRegistryServiceTest {

    private static IdentityClient.UserInfo grader(UUID id) {
        return new IdentityClient.UserInfo(id, "grader01", "Nguyen Van A", "GRADER", true);
    }

    @Test
    void list_mergesRegistryWithIdentityProfiles() {
        JdbcExamRepository repository = mock(JdbcExamRepository.class);
        IdentityClient identity = mock(IdentityClient.class);
        UUID examId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        when(repository.findExamGraders(examId)).thenReturn(List.of(userId));
        when(identity.usersLookup(List.of(userId))).thenReturn(Map.of(userId, grader(userId)));
        GraderRegistryService service = new GraderRegistryService(repository, identity);

        Map<String, Object> result = service.list(examId);

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) result.get("items");
        assertThat(items).hasSize(1);
        assertThat(items.get(0)).containsEntry("userId", userId)
            .containsEntry("username", "grader01").containsEntry("fullName", "Nguyen Van A");
    }

    @Test
    void list_identityDown_returnsUserIdsOnly() {
        JdbcExamRepository repository = mock(JdbcExamRepository.class);
        GraderRegistryService service = new GraderRegistryService(repository, null);
        UUID examId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        when(repository.findExamGraders(examId)).thenReturn(List.of(userId));

        Map<String, Object> result = service.list(examId);

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) result.get("items");
        assertThat(items.get(0)).containsEntry("userId", userId);
    }

    @Test
    void add_activeGrader_registers() {
        JdbcExamRepository repository = mock(JdbcExamRepository.class);
        IdentityClient identity = mock(IdentityClient.class);
        UUID examId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        when(identity.usersLookup(List.of(userId))).thenReturn(Map.of(userId, grader(userId)));
        GraderRegistryService service = new GraderRegistryService(repository, identity);

        Map<String, Object> result = service.add(examId, Map.of("userId", userId.toString()), null);

        assertThat(result).containsEntry("registered", true);
        verify(repository).addExamGrader(examId, userId, null);
    }

    @Test
    void add_nonGraderRole_throws422() {
        JdbcExamRepository repository = mock(JdbcExamRepository.class);
        IdentityClient identity = mock(IdentityClient.class);
        UUID userId = UUID.randomUUID();
        when(identity.usersLookup(List.of(userId))).thenReturn(Map.of(userId,
            new IdentityClient.UserInfo(userId, "eo01", "Office", "EXAM_OFFICE", true)));
        GraderRegistryService service = new GraderRegistryService(repository, identity);

        assertThatThrownBy(() -> service.add(UUID.randomUUID(), Map.of("userId", userId.toString()), null))
            .isInstanceOf(ResponseStatusException.class)
            .hasMessageContaining("GRADER_NOT_REGISTERED");
        verify(repository, never()).addExamGrader(any(), any(), any());
    }

    @Test
    void add_inactiveOrMissingUser_throws422() {
        JdbcExamRepository repository = mock(JdbcExamRepository.class);
        IdentityClient identity = mock(IdentityClient.class);
        UUID userId = UUID.randomUUID();
        when(identity.usersLookup(List.of(userId))).thenReturn(Map.of());
        GraderRegistryService service = new GraderRegistryService(repository, identity);

        assertThatThrownBy(() -> service.add(UUID.randomUUID(), Map.of("userId", userId.toString()), null))
            .isInstanceOf(ResponseStatusException.class)
            .hasMessageContaining("GRADER_NOT_REGISTERED");
    }

    @Test
    void remove_existing_deletes() {
        JdbcExamRepository repository = mock(JdbcExamRepository.class);
        GraderRegistryService service = new GraderRegistryService(repository, mock(IdentityClient.class));
        UUID examId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        when(repository.removeExamGrader(examId, userId)).thenReturn(1);

        assertThat(service.remove(examId, userId)).containsEntry("registered", false);
    }

    @Test
    void remove_missing_throws404() {
        JdbcExamRepository repository = mock(JdbcExamRepository.class);
        GraderRegistryService service = new GraderRegistryService(repository, mock(IdentityClient.class));
        when(repository.removeExamGrader(any(), any())).thenReturn(0);

        assertThatThrownBy(() -> service.remove(UUID.randomUUID(), UUID.randomUUID()))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
    }
}
