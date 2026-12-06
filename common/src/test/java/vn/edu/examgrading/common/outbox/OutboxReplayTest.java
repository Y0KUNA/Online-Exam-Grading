package vn.edu.examgrading.common.outbox;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
@SuppressWarnings("null")
class OutboxReplayTest {

    @Mock private JdbcTemplate jdbc;

    private void stubStatus(String status) {
        when(jdbc.queryForList(contains("from outbox_event where event_id=?"), any(UUID.class)))
            .thenReturn(status == null ? List.of() : List.of(Map.of("status", status)));
    }

    @Test
    void replay_dead_resetsToPending() {
        UUID eventId = UUID.randomUUID();
        stubStatus("DEAD");
        when(jdbc.update(contains("status='PENDING'"), eq(eventId))).thenReturn(1);

        Map<String, Object> res = OutboxReplay.replay(jdbc, eventId);

        assertEquals("PENDING", res.get("status"));
        assertEquals(eventId, res.get("eventId"));
        verify(jdbc).update(contains("attempts=0"), eq(eventId));
    }

    @Test
    void replay_missing_404() {
        stubStatus(null);
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> OutboxReplay.replay(jdbc, UUID.randomUUID()));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        assertEquals("OUTBOX_EVENT_NOT_FOUND", ex.getReason());
    }

    @Test
    void replay_pending_409() {
        stubStatus("PENDING");
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> OutboxReplay.replay(jdbc, UUID.randomUUID()));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("OUTBOX_EVENT_NOT_REPLAYABLE", ex.getReason());
        verify(jdbc, never()).update(anyString(), any(UUID.class));
    }

    @Test
    void replay_sent_409() {
        stubStatus("SENT");
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> OutboxReplay.replay(jdbc, UUID.randomUUID()));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
    }
}
