package vn.edu.examgrading.resultreview.outbox;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import vn.edu.examgrading.common.outbox.JdbcOutboxPublisher;
import vn.edu.examgrading.common.outbox.JdbcOutboxRelay;
import vn.edu.examgrading.common.outbox.OutboxDeliveryException;
import vn.edu.examgrading.common.outbox.OutboxEventRecord;
import vn.edu.examgrading.common.outbox.OutboxReplay;
import vn.edu.examgrading.common.outbox.OutboxRoute;

import static org.junit.jupiter.api.Assertions.*;

/**
 * §12 end-to-end outbox IT on the compose PostgreSQL {@code result_review_it}
 * database: publisher + relay + replay against the real {@code outbox_event}
 * table (Flyway V6). Routes are fakes — HTTP delivery is covered by route unit
 * tests; this verifies persistence, ordering, backoff/DEAD and replay.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@SuppressWarnings("null")
class OutboxRelayIT {

    private JdbcTemplate jdbc;
    private JdbcOutboxPublisher publisher;
    private RecordingRoute route;
    private JdbcOutboxRelay relay;

    private static String dbPassword() {
        String pw = System.getenv("POSTGRES_PASSWORD");
        if (pw != null && !pw.isBlank()) return pw;
        try {
            Path env = Path.of("..").resolve(".env");
            if (Files.exists(env)) {
                for (String line : Files.readAllLines(env)) {
                    if (line.startsWith("POSTGRES_PASSWORD=")) {
                        return line.substring(line.indexOf('=') + 1).trim();
                    }
                }
            }
        } catch (Exception ignored) { }
        return "change-me";
    }

    @BeforeAll
    void migrate() {
        String url = System.getenv().getOrDefault("IT_DB_URL",
            "jdbc:postgresql://localhost:5435/result_review_it");
        String user = System.getenv().getOrDefault("IT_DB_USER", "exam_grading");
        String password = System.getenv().getOrDefault("IT_DB_PASSWORD", dbPassword());

        DriverManagerDataSource admin = new DriverManagerDataSource();
        admin.setDriverClassName("org.postgresql.Driver");
        admin.setUrl(url);
        admin.setUsername(user);
        admin.setPassword(password);
        JdbcTemplate reset = new JdbcTemplate(admin);
        reset.update("drop schema public cascade");
        reset.update("create schema public");

        Flyway.configure()
            .dataSource(url, user, password)
            .locations("classpath:db/migration")
            .load()
            .migrate();

        DriverManagerDataSource ds = new DriverManagerDataSource();
        ds.setDriverClassName("org.postgresql.Driver");
        ds.setUrl(url);
        ds.setUsername(user);
        ds.setPassword(password);
        jdbc = new JdbcTemplate(ds);
        publisher = new JdbcOutboxPublisher(jdbc);
        route = new RecordingRoute();
        relay = new JdbcOutboxRelay(jdbc, new DataSourceTransactionManager(ds),
            List.of(route), new SimpleMeterRegistry(), 20, 50);
    }

    @BeforeEach
    void clean() {
        jdbc.update("delete from outbox_event");
        route.reset();
    }

    private UUID enqueue(UUID aggregate, String key, String payload) {
        UUID id = publisher.enqueue(aggregate, "test.event", "test-service", payload, key);
        assertNotNull(id);
        return id;
    }

    private String status(UUID eventId) {
        return jdbc.queryForObject("select status from outbox_event where event_id=?",
            String.class, eventId);
    }

    private void makeDue(UUID eventId) {
        jdbc.update("update outbox_event set next_attempt_at=now() where event_id=?", eventId);
    }

    @Test
    void publisher_duplicateKey_isNoop() {
        UUID agg = UUID.randomUUID();
        UUID first = enqueue(agg, "dup-key", "{}");
        UUID second = publisher.enqueue(agg, "test.event", "test-service", "{}", "dup-key");
        assertNull(second);
        assertEquals(1, jdbc.queryForObject(
            "select count(*) from outbox_event where idempotency_key='dup-key'", Integer.class));
        assertEquals("PENDING", status(first));
    }

    @Test
    void sweep_deliversInAggregateOrder() {
        UUID agg = UUID.randomUUID();
        UUID e1 = enqueue(agg, "ord-1", "{}");
        UUID e2 = enqueue(agg, "ord-2", "{}");
        UUID other = enqueue(UUID.randomUUID(), "ord-3", "{}");

        relay.sweep();

        // §12: only the earliest non-SENT event per aggregate is claimed per
        // sweep — e2 is blocked by e1 until the next sweep.
        assertEquals("SENT", status(e1));
        assertEquals("PENDING", status(e2));
        assertEquals("SENT", status(other));

        relay.sweep();
        assertEquals("SENT", status(e2));
        // Same-aggregate events delivered in enqueue order.
        List<String> keys = route.deliveredKeys();
        assertTrue(keys.indexOf("ord-1") < keys.indexOf("ord-2"));
        assertEquals(3, keys.size());
    }

    @Test
    void ordering_laterEventWaitsUntilEarlierDelivered() {
        UUID agg = UUID.randomUUID();
        UUID e1 = enqueue(agg, "blk-1", "{}");
        UUID e2 = enqueue(agg, "blk-2", "{}");
        route.failOnce.add("blk-1");

        relay.sweep();
        // e1 failed once → PENDING with backoff; e2 must NOT have been attempted.
        assertEquals("PENDING", status(e1));
        assertEquals("PENDING", status(e2));
        assertFalse(route.deliveredKeys().contains("blk-2"));
        assertEquals(1, route.attemptsOf("blk-1"));

        makeDue(e1);
        relay.sweep();
        assertEquals("SENT", status(e1));
        // e2 was blocked during e1's failure; it needs its own sweep claim.
        relay.sweep();
        assertEquals("SENT", status(e2));
        List<String> keys = route.deliveredKeys();
        assertTrue(keys.indexOf("blk-1") < keys.lastIndexOf("blk-2"));
    }

    @Test
    void retryableFailure_backsOffThenDelivers() {
        UUID agg = UUID.randomUUID();
        UUID e1 = enqueue(agg, "retry-1", "{}");
        route.failTimes.put("retry-1", 2);

        relay.sweep();
        assertEquals("PENDING", status(e1));
        Integer attempts = jdbc.queryForObject(
            "select attempts from outbox_event where event_id=?", Integer.class, e1);
        assertEquals(1, attempts);
        // next_attempt_at pushed into the future by backoff.
        Boolean future = jdbc.queryForObject(
            "select next_attempt_at > now() from outbox_event where event_id=?",
            Boolean.class, e1);
        assertTrue(future);

        makeDue(e1);
        relay.sweep();
        assertEquals(2, jdbc.queryForObject(
            "select attempts from outbox_event where event_id=?", Integer.class, e1));
        makeDue(e1);
        relay.sweep();
        assertEquals("SENT", status(e1));
    }

    @Test
    void businessRejection_marksDead_thenReplay_redelivers() {
        UUID agg = UUID.randomUUID();
        UUID e1 = enqueue(agg, "dead-1", "{}");
        route.reject.add("dead-1");

        relay.sweep();
        assertEquals("DEAD", status(e1));

        Map<String, Object> replay = OutboxReplay.replay(jdbc, e1);
        assertEquals("PENDING", replay.get("status"));

        route.reject.remove("dead-1");
        makeDue(e1);
        relay.sweep();
        assertEquals("SENT", status(e1));
        assertTrue(route.deliveredKeys().contains("dead-1"));
    }

    @Test
    void maxAttempts_marksDead() {
        UUID agg = UUID.randomUUID();
        UUID e1 = enqueue(agg, "max-1", "{}");
        jdbc.update("update outbox_event set attempts=19 where event_id=?", e1);
        route.failAlways.add("max-1");

        relay.sweep();

        assertEquals("DEAD", status(e1));
        assertEquals(20, jdbc.queryForObject(
            "select attempts from outbox_event where event_id=?", Integer.class, e1));
    }

    @Test
    void alreadyAtTarget_marksSent() {
        UUID agg = UUID.randomUUID();
        UUID e1 = enqueue(agg, "att-1", "{}");
        route.alreadyAt.add("att-1");

        relay.sweep();

        assertEquals("SENT", status(e1));
    }

    @Test
    void unknownRouteType_marksDead() {
        UUID eventId = UUID.randomUUID();
        jdbc.update("""
            insert into outbox_event(event_id,aggregate_id,type,target_service,payload,
                idempotency_key,status,next_attempt_at,created_at)
            values(?,?,?,'test-service','{}'::jsonb,'noroute', 'PENDING', now(), now())
            """, eventId, UUID.randomUUID(), "no.such.route");

        relay.sweep();

        assertEquals("DEAD", status(eventId));
    }

    /** Fake route: records deliveries, fails/rejects per idempotency key. */
    static class RecordingRoute implements OutboxRoute {
        final List<String> calls = new ArrayList<>();
        final Set<String> failOnce = ConcurrentHashMap.newKeySet();
        final Map<String, Integer> failTimes = new ConcurrentHashMap<>();
        final Set<String> failAlways = ConcurrentHashMap.newKeySet();
        final Set<String> reject = ConcurrentHashMap.newKeySet();
        final Set<String> alreadyAt = ConcurrentHashMap.newKeySet();

        void reset() {
            calls.clear(); failOnce.clear(); failTimes.clear();
            failAlways.clear(); reject.clear(); alreadyAt.clear();
        }

        List<String> deliveredKeys() { return calls; }

        int attemptsOf(String key) {
            return (int) calls.stream().filter(key::equals).count();
        }

        @Override public String type() { return "test.event"; }

        @Override public void send(OutboxEventRecord event) {
            calls.add(event.idempotencyKey());
            String key = event.idempotencyKey();
            if (alreadyAt.contains(key)) {
                throw OutboxDeliveryException.alreadyAtTarget("done");
            }
            if (reject.contains(key)) {
                throw OutboxDeliveryException.businessRejected("bad request");
            }
            if (failAlways.contains(key)) {
                throw OutboxDeliveryException.retryable("always fails");
            }
            Integer remaining = failTimes.get(key);
            if (remaining != null && remaining > 0) {
                failTimes.put(key, remaining - 1);
                throw OutboxDeliveryException.retryable("flaky " + remaining);
            }
            if (failOnce.remove(key)) {
                throw OutboxDeliveryException.retryable("first attempt fails");
            }
        }
    }
}
