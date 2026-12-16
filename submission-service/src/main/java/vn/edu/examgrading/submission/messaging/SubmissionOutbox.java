package vn.edu.examgrading.submission.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import vn.edu.examgrading.submission.repository.SubmissionOutboxRepository;

/** Writes processing messages in the same database transaction as their job row. */
@Component
public class SubmissionOutbox {
    private static final ObjectMapper JSON = new ObjectMapper();
    private final SubmissionOutboxRepository outboxRepository;
    @Autowired
    public SubmissionOutbox(SubmissionOutboxRepository outboxRepository) { this.outboxRepository = outboxRepository; }
    /** Compatibility constructor for call sites that have not yet injected the repository. */
    public SubmissionOutbox(JdbcTemplate jdbcTemplate) { this(new SubmissionOutboxRepository(jdbcTemplate)); }
    public void enqueueValidate(ValidationWorker.ValidateJobMessage message) { enqueue("VALIDATE", message); }
    public void enqueueAnonymize(AnonymizeJobMessage message) { enqueue("ANONYMIZE", message); }
    private void enqueue(String type, Object message) {
        try {
            outboxRepository.enqueue(UUID.randomUUID(), type, JSON.writeValueAsString(message));
        } catch (Exception e) {
            throw new IllegalStateException("Unable to persist processing outbox event", e);
        }
    }
}
