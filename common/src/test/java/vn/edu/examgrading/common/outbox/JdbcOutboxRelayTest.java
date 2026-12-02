package vn.edu.examgrading.common.outbox;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

@ExtendWith(MockitoExtension.class)
@SuppressWarnings("null")
class JdbcOutboxRelayTest {

    @Mock private JdbcTemplate jdbc;
    @Mock private PlatformTransactionManager txManager;

    private SimpleMeterRegistry meters;
    private final UUID aggregateId = UUID.randomUUID();

    private OutboxEventRecord event(int attempts) {
        return new OutboxEventRecord(UUID.randomUUID(), aggregateId, "test.event",
            "target-service", "{}", "key-" + UUID.randomUUID(), attempts, Instant.now());
    }

    private void stubClaim(List<OutboxEventRecord> events) {
        lenient().doReturn(events).when(jdbc).query(contains("for update skip locked"),
            ArgumentMatchers.<RowMapper<OutboxEventRecord>>any(), anyInt());

    }

    @BeforeEach
    void setUp() {
        meters = new SimpleMeterRegistry();
        lenient().when(txManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
    }

    @Test
    void sweep_success_marksSent() {
        OutboxEventRecord e = event(0);
        stubClaim(List.of(e));
        AtomicInteger sent = new AtomicInteger();
        JdbcOutboxRelay r = new JdbcOutboxRelay(jdbc, txManager, List.of(new OutboxRoute() {
            @Override public String type() { return "test.event"; }
            @Override public void send(OutboxEventRecord ev) { sent.incrementAndGet(); }
        }), meters, 20, 10);

        assertEquals(1, r.sweep());
        assertEquals(1, sent.get());
        verify(jdbc).update(contains("status='SENT'"), eq(e.eventId()));
        verify(jdbc, never()).update(contains("attempts=?"), any(), any(), any(), any());
    }

    @Test
    void sweep_retryable_failure_backsOff() {
        OutboxEventRecord e = event(0);
        stubClaim(List.of(e));
        JdbcOutboxRelay r = new JdbcOutboxRelay(jdbc, txManager, List.of(new OutboxRoute() {
            @Override public String type() { return "test.event"; }
            @Override public void send(OutboxEventRecord ev) { throw OutboxDeliveryException.retryable("boom"); }
        }), meters, 20, 10, Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC));

        r.sweep();

        // first failure → attempts=1, next attempt in 5s
        verify(jdbc).update(contains("next_attempt_at=?"), eq(1), any(), eq("boom"), eq(e.eventId()));
        verify(jdbc, never()).update(contains("status='SENT'"), any(UUID.class));
    }

    @Test
    void sweep_retryable_exhaustsAttempts_marksDead() {
        OutboxEventRecord e = event(19); // next failure → attempts=20 >= maxAttempts
        stubClaim(List.of(e));
        JdbcOutboxRelay r = new JdbcOutboxRelay(jdbc, txManager, List.of(new OutboxRoute() {
            @Override public String type() { return "test.event"; }
            @Override public void send(OutboxEventRecord ev) { throw new RuntimeException("down"); }
        }), meters, 20, 10);

        r.sweep();

        verify(jdbc).update(contains("status='DEAD'"), eq(20), any(), eq(e.eventId()));
        assertEquals(1.0, meters.counter("outbox_dead_total").count());
    }

    @Test
    void sweep_businessRejection_marksDeadImmediately() {
        OutboxEventRecord e = event(0);
        stubClaim(List.of(e));
        JdbcOutboxRelay r = new JdbcOutboxRelay(jdbc, txManager, List.of(new OutboxRoute() {
            @Override public String type() { return "test.event"; }
            @Override public void send(OutboxEventRecord ev) {
                throw OutboxDeliveryException.businessRejected("ILLEGAL_TRANSITION");
            }
        }), meters, 20, 10);

        r.sweep();

        verify(jdbc).update(contains("status='DEAD'"), eq(1), eq("ILLEGAL_TRANSITION"), eq(e.eventId()));
        assertEquals(1.0, meters.counter("outbox_dead_total").count());
    }

    @Test
    void sweep_alreadyAtTarget_marksSent() {
        OutboxEventRecord e = event(3);
        stubClaim(List.of(e));
        JdbcOutboxRelay r = new JdbcOutboxRelay(jdbc, txManager, List.of(new OutboxRoute() {
            @Override public String type() { return "test.event"; }
            @Override public void send(OutboxEventRecord ev) {
                throw OutboxDeliveryException.alreadyAtTarget("status already REVIEW_REQUIRED");
            }
        }), meters, 20, 10);

        r.sweep();

        verify(jdbc).update(contains("status='SENT'"), eq(e.eventId()));
        assertEquals(0.0, meters.counter("outbox_dead_total").count());
    }

    @Test
    void sweep_unknownRoute_marksDead() {
        OutboxEventRecord e = event(0);
        stubClaim(List.of(e));
        // relay built in setUp has route "test.event" — build one with no routes
        JdbcOutboxRelay r = new JdbcOutboxRelay(jdbc, txManager, List.of(), meters, 20, 10);

        r.sweep();

        verify(jdbc).update(contains("status='DEAD'"), anyInt(), contains("NO_ROUTE"), eq(e.eventId()));
    }

    @Test
    void nextAttemptAfter_backoffSchedule() {
        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        assertEquals(5, JdbcOutboxRelay.nextAttemptAfter(1, now).getEpochSecond() - now.getEpochSecond());
        assertEquals(30, JdbcOutboxRelay.nextAttemptAfter(2, now).getEpochSecond() - now.getEpochSecond());
        assertEquals(120, JdbcOutboxRelay.nextAttemptAfter(3, now).getEpochSecond() - now.getEpochSecond());
        assertEquals(600, JdbcOutboxRelay.nextAttemptAfter(4, now).getEpochSecond() - now.getEpochSecond());
        assertEquals(1800, JdbcOutboxRelay.nextAttemptAfter(5, now).getEpochSecond() - now.getEpochSecond());
        assertEquals(1800, JdbcOutboxRelay.nextAttemptAfter(99, now).getEpochSecond() - now.getEpochSecond());
    }

    @Test
    void publisher_enqueue_insertsPendingEvent() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        JdbcOutboxPublisher publisher = new JdbcOutboxPublisher(jdbc);
        when(jdbc.update(contains("insert into outbox_event"), any(), any(), any(), any(), any(), any()))
            .thenReturn(1);

        UUID id = publisher.enqueue(aggregateId, "submission.status", "submission-service",
            "{\"newStatus\":\"COMPLETED\"}", "agg-1:status:1");

        assertNotNull(id);
        verify(jdbc).update(contains("on conflict (idempotency_key) do nothing"),
            any(), eq(aggregateId), eq("submission.status"), eq("submission-service"),
            eq("{\"newStatus\":\"COMPLETED\"}"), eq("agg-1:status:1"));
    }

    @Test
    void publisher_enqueue_duplicateKey_returnsNull() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        JdbcOutboxPublisher publisher = new JdbcOutboxPublisher(jdbc);
        when(jdbc.update(contains("insert into outbox_event"), any(), any(), any(), any(), any(), any()))
            .thenReturn(0);

        assertNull(publisher.enqueue(aggregateId, "t", "svc", "{}", "dup"));
    }
}
