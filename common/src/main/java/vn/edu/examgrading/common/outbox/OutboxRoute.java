package vn.edu.examgrading.common.outbox;

/**
 * Delivers one outbox event type to its target service. Implementations perform
 * the signed service-to-service HTTP call; the {@code Idempotency-Key} header
 * must carry {@link OutboxEventRecord#idempotencyKey()}.
 */
public interface OutboxRoute {
    /** Matches {@code outbox_event.type}. */
    String type();

    /**
     * Sends the event. Throw {@link OutboxDeliveryException} to control the
     * outcome; any other exception is treated as retryable.
     */
    void send(OutboxEventRecord event);
}
