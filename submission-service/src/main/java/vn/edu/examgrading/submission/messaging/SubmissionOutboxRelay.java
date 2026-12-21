package vn.edu.examgrading.submission.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.UUID;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.examgrading.submission.repository.SubmissionOutboxRepository;
import java.util.concurrent.TimeUnit;

/** Relays committed outbox records to RabbitMQ. Duplicate delivery is safe by job ID. */
@Component
public class SubmissionOutboxRelay {
    private static final ObjectMapper JSON = new ObjectMapper();
    private final SubmissionOutboxRepository outboxRepository;
    private final RabbitTemplate rabbitTemplate;
    public SubmissionOutboxRelay(SubmissionOutboxRepository outboxRepository, RabbitTemplate rabbitTemplate) {
        this.outboxRepository = outboxRepository; this.rabbitTemplate = rabbitTemplate;
    }
    @Scheduled(fixedDelayString = "${app.outbox.relay-delay-ms:500}")
    @Transactional
    public void relayPending() {
        List<SubmissionOutboxRepository.Event> events = outboxRepository.lockPending(50);
        for (SubmissionOutboxRepository.Event event : events) {
            try {
                if ("VALIDATE".equals(event.type())) publish(event, "validate", JSON.readValue(event.payload(), ValidationWorker.ValidateJobMessage.class));
                else if ("ANONYMIZE".equals(event.type())) publish(event, "anonymize", JSON.readValue(event.payload(), AnonymizeJobMessage.class));
                else throw new IllegalStateException("Unknown outbox message type: " + event.type());
                outboxRepository.markSent(event.id());
            } catch (Exception e) {
                outboxRepository.recordFailure(event.id(), e.getMessage());
            }
        }
    }

    private void publish(SubmissionOutboxRepository.Event event, String routingKey, Object message) throws Exception {
        CorrelationData correlation = new CorrelationData(event.id().toString());
        rabbitTemplate.convertAndSend("submission.processing", routingKey, message, correlation);
        CorrelationData.Confirm confirm = correlation.getFuture().get(10, TimeUnit.SECONDS);
        if (!confirm.isAck()) throw new IllegalStateException("RabbitMQ rejected outbox event: " + confirm.getReason());
    }
}
