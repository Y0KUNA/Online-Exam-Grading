package vn.edu.examgrading.common.outbox;

/**
 * Delivery outcome signalled by an {@link OutboxRoute}.
 * {@link Kind#RETRYABLE} → attempts+1 with backoff (DEAD after max attempts);
 * {@link Kind#BUSINESS_REJECTED} → DEAD immediately; {@link Kind#ALREADY_AT_TARGET}
 * → SENT (target already reached the desired state, e.g. ILLEGAL_TRANSITION
 * replay where the status is already correct, §12 rule 3).
 */
public class OutboxDeliveryException extends RuntimeException {

    public enum Kind { RETRYABLE, BUSINESS_REJECTED, ALREADY_AT_TARGET }

    private final Kind kind;

    private OutboxDeliveryException(Kind kind, String message, Throwable cause) {
        super(message, cause);
        this.kind = kind;
    }

    public Kind kind() { return kind; }

    public static OutboxDeliveryException retryable(String message) {
        return new OutboxDeliveryException(Kind.RETRYABLE, message, null);
    }

    public static OutboxDeliveryException retryable(Throwable cause) {
        return new OutboxDeliveryException(Kind.RETRYABLE,
            cause == null ? null : cause.getMessage(), cause);
    }

    public static OutboxDeliveryException businessRejected(String message) {
        return new OutboxDeliveryException(Kind.BUSINESS_REJECTED, message, null);
    }

    public static OutboxDeliveryException alreadyAtTarget(String message) {
        return new OutboxDeliveryException(Kind.ALREADY_AT_TARGET, message, null);
    }
}
