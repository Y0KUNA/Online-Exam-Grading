package vn.edu.examgrading.resultreview.config;

import java.util.List;
import vn.edu.examgrading.common.outbox.JdbcOutboxPublisher;
import vn.edu.examgrading.common.outbox.JdbcOutboxRelay;
import vn.edu.examgrading.common.outbox.OutboxRelayJob;
import vn.edu.examgrading.common.outbox.OutboxRoute;
import vn.edu.examgrading.common.outbox.SubmissionFinalizeOutboxRoute;
import vn.edu.examgrading.common.outbox.SubmissionStatusOutboxRoute;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;

/** §12 outbox wiring for result-review-service. */
@Configuration
public class OutboxConfig {

    private static final String CALLER = "result-review-service";

    @Bean
    public JdbcOutboxPublisher outboxPublisher(JdbcTemplate jdbc) {
        return new JdbcOutboxPublisher(jdbc);
    }

    @Bean
    public JdbcOutboxRelay outboxRelay(JdbcTemplate jdbc, PlatformTransactionManager txManager,
            List<OutboxRoute> routes, MeterRegistry meters) {
        return new JdbcOutboxRelay(jdbc, txManager, routes, meters, 20, 50);
    }

    @Bean
    public OutboxRelayJob outboxRelayJob(JdbcOutboxRelay relay) {
        return new OutboxRelayJob(relay);
    }

    /** Result → Submission {@code /status}: T13/T14 evaluation, T15a/T16/T23 decisions, T20–T22. */
    @Bean
    public OutboxRoute submissionStatusRoute(
            @Value("${app.services.submission-url:http://localhost:8082}") String baseUrl,
            @Value("${app.internal.hmac-secret:replace-with-a-32-byte-minimum-secret}") String secret) {
        return new SubmissionStatusOutboxRoute(baseUrl, secret, CALLER);
    }

    /** Result → Submission {@code /finalize}: T20 finalize saga. */
    @Bean
    public OutboxRoute submissionFinalizeRoute(
            @Value("${app.services.submission-url:http://localhost:8082}") String baseUrl,
            @Value("${app.internal.hmac-secret:replace-with-a-32-byte-minimum-secret}") String secret) {
        return new SubmissionFinalizeOutboxRoute(baseUrl, secret, CALLER);
    }
}
