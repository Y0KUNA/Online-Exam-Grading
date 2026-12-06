package vn.edu.examgrading.common.outbox;

import org.springframework.scheduling.annotation.Scheduled;

/**
 * Scheduled wrapper around {@link JdbcOutboxRelay#sweep()} per §12
 * ({@code OUTBOX_RELAY_INTERVAL_MS}, default 2000ms). Register as a bean in
 * services that have {@code @EnableScheduling}; calling {@link #run()} manually
 * is equivalent to {@code sweep()}.
 */
public class OutboxRelayJob {

    private final JdbcOutboxRelay relay;

    public OutboxRelayJob(JdbcOutboxRelay relay) {
        this.relay = relay;
    }

    @Scheduled(fixedDelayString = "${OUTBOX_RELAY_INTERVAL_MS:2000}",
        initialDelayString = "${OUTBOX_RELAY_INTERVAL_MS:2000}")
    public void run() {
        relay.sweep();
    }
}
