package vn.edu.examgrading.common.outbox;

import java.time.Instant;
import java.util.UUID;

/** Row of the §12 {@code outbox_event} table. {@code payload} is the raw JSON text. */
public record OutboxEventRecord(UUID eventId, UUID aggregateId, String type,
        String targetService, String payload, String idempotencyKey,
        int attempts, Instant createdAt) { }
