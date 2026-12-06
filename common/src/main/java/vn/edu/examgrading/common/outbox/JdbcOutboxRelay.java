package vn.edu.examgrading.common.outbox;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * §12 relay: claims due PENDING events with {@code FOR UPDATE SKIP LOCKED},
 * sends the oldest not-yet-SENT event per {@code aggregate_id} first (later
 * events of the same aggregate wait), then marks SENT / schedules a backoff
 * retry / marks DEAD. Backoff 5s → 30s → 2m → 10m → 30m (cap), DEAD after
 * {@code maxAttempts} failures with the {@code outbox_dead_total} metric.
 *
 * <p>Services register this as a bean together with their {@link OutboxRoute}
 * implementations and schedule {@link #sweep()} (e.g. via
 * {@link OutboxRelayJob}); {@link #sweep()} is also safe to call manually.
 */
@SuppressWarnings("null")
public class JdbcOutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(JdbcOutboxRelay.class);
    private static final long[] BACKOFF_SECONDS = {5, 30, 120, 600, 1800};
    private static final int ERROR_MAX = 500;

    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;
    private final Map<String, OutboxRoute> routes;
    private final Counter deadCounter;
    private final int maxAttempts;
    private final int batchSize;
    private final Clock clock;

    public JdbcOutboxRelay(JdbcTemplate jdbc, PlatformTransactionManager txManager,
            List<OutboxRoute> routes, MeterRegistry meters,
            int maxAttempts, int batchSize) {
        this(jdbc, txManager, routes, meters, maxAttempts, batchSize, Clock.systemUTC());
    }

    public JdbcOutboxRelay(JdbcTemplate jdbc, PlatformTransactionManager txManager,
            List<OutboxRoute> routes, MeterRegistry meters,
            int maxAttempts, int batchSize, Clock clock) {
        this.jdbc = jdbc;
        this.tx = new TransactionTemplate(txManager);
        this.routes = new HashMap<>();
        for (OutboxRoute route : routes) {
            OutboxRoute previous = this.routes.put(route.type(), route);
            if (previous != null) {
                throw new IllegalArgumentException("duplicate outbox route type: " + route.type());
            }
        }
        this.deadCounter = meters == null ? null
            : Counter.builder("outbox_dead_total").register(meters);
        this.maxAttempts = maxAttempts;
        this.batchSize = batchSize;
        this.clock = clock;
    }

    /** Claims and delivers one batch. Returns the number of events processed. */
    public int sweep() {
        Integer processed = tx.execute(status -> {
            List<OutboxEventRecord> events = claim();
            for (OutboxEventRecord event : events) {
                deliver(event);
            }
            return events.size();
        });
        return processed == null ? 0 : processed;
    }

    private List<OutboxEventRecord> claim() {
        return jdbc.query("""
            select e.event_id, e.aggregate_id, e.type, e.target_service,
                   e.payload::text as payload, e.idempotency_key, e.attempts, e.created_at
            from outbox_event e
            where e.status='PENDING' and e.next_attempt_at <= now()
              and not exists (
                  select 1 from outbox_event p
                  where p.aggregate_id = e.aggregate_id and p.status <> 'SENT'
                    and p.seq < e.seq)
            order by e.seq
            limit ?
            for update skip locked
            """, this::mapRow, batchSize);
    }

    private OutboxEventRecord mapRow(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        return new OutboxEventRecord(
            (UUID) rs.getObject("event_id"),
            (UUID) rs.getObject("aggregate_id"),
            rs.getString("type"),
            rs.getString("target_service"),
            rs.getString("payload"),
            rs.getString("idempotency_key"),
            rs.getInt("attempts"),
            ((Timestamp) rs.getTimestamp("created_at")).toInstant());
    }

    private void deliver(OutboxEventRecord event) {
        OutboxRoute route = routes.get(event.type());
        try {
            if (route == null) {
                throw OutboxDeliveryException.businessRejected("NO_ROUTE:" + event.type());
            }
            route.send(event);
            markSent(event.eventId());
        } catch (OutboxDeliveryException e) {
            handleFailure(event, e.kind(), e);
        } catch (Exception e) {
            handleFailure(event, OutboxDeliveryException.Kind.RETRYABLE, e);
        }
    }

    private void handleFailure(OutboxEventRecord event,
            OutboxDeliveryException.Kind kind, Exception cause) {
        if (kind == OutboxDeliveryException.Kind.ALREADY_AT_TARGET) {
            markSent(event.eventId());
            return;
        }
        if (kind == OutboxDeliveryException.Kind.BUSINESS_REJECTED) {
            markDead(event, cause);
            return;
        }
        int attempts = event.attempts() + 1;
        String error = truncate(cause == null ? "delivery failed" : cause.getMessage());
        if (attempts >= maxAttempts) {
            jdbc.update("""
                update outbox_event set status='DEAD', attempts=?, last_error=? where event_id=?
                """, attempts, error, event.eventId());
            onDead(event, attempts, error);
            return;
        }
        long delaySeconds = BACKOFF_SECONDS[Math.min(attempts - 1, BACKOFF_SECONDS.length - 1)];
        jdbc.update("""
            update outbox_event set attempts=?, next_attempt_at=?, last_error=? where event_id=?
            """, attempts, Timestamp.from(clock.instant().plusSeconds(delaySeconds)), error, event.eventId());
    }

    private void markSent(UUID eventId) {
        jdbc.update("""
            update outbox_event set status='SENT', sent_at=now() where event_id=? and status='PENDING'
            """, eventId);
    }

    private void markDead(OutboxEventRecord event, Exception cause) {
        String error = truncate(cause == null ? "business rejection" : cause.getMessage());
        jdbc.update("""
            update outbox_event set status='DEAD', attempts=?, last_error=? where event_id=?
            """, event.attempts() + 1, error, event.eventId());
        onDead(event, event.attempts() + 1, error);
    }

    private void onDead(OutboxEventRecord event, int attempts, String error) {
        if (deadCounter != null) deadCounter.increment();
        log.error("outbox event {} type={} aggregate={} attempts={} DEAD: {}",
            event.eventId(), event.type(), event.aggregateId(), attempts, error);
    }

    private static String truncate(String message) {
        if (message == null) return null;
        return message.length() <= ERROR_MAX ? message : message.substring(0, ERROR_MAX);
    }

    /** Exposed for tests/diagnostics. */
    public static Instant nextAttemptAfter(int attempts, Instant now) {
        long delay = BACKOFF_SECONDS[Math.min(Math.max(attempts - 1, 0), BACKOFF_SECONDS.length - 1)];
        return now.plusSeconds(delay);
    }
}
