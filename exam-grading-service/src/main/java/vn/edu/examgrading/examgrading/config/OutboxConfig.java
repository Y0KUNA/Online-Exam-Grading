package vn.edu.examgrading.examgrading.config;

import java.util.List;
import vn.edu.examgrading.common.outbox.HttpPostOutboxRoute;
import vn.edu.examgrading.common.outbox.JdbcOutboxPublisher;
import vn.edu.examgrading.common.outbox.JdbcOutboxRelay;
import vn.edu.examgrading.common.outbox.OutboxRelayJob;
import vn.edu.examgrading.common.outbox.OutboxRoute;
import vn.edu.examgrading.common.outbox.SubmissionStatusOutboxRoute;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;

/** §12 outbox wiring for exam-grading-service. */
@Configuration
public class OutboxConfig {

    private static final String CALLER = "exam-grading-service";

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

    /** Exam&Grading → Submission {@code /status}: bulk T12, SINGLE_REVIEW T15b. */
    @Bean
    public OutboxRoute submissionStatusRoute(
            @Value("${SUBMISSION_URL:http://submission-service:8082}") String baseUrl,
            @Value("${app.internal.hmac-secret:replace-with-a-32-byte-minimum-secret}") String secret) {
        return new SubmissionStatusOutboxRoute(baseUrl, secret, CALLER);
    }

    /** Exam&Grading → Result: §9.1 evaluation trigger after an attempt confirms. */
    @Bean
    public OutboxRoute resultAttemptsConfirmedRoute(
            @Value("${RESULT_REVIEW_URL:http://result-review-service:8084}") String baseUrl,
            @Value("${app.internal.hmac-secret:replace-with-a-32-byte-minimum-secret}") String secret) {
        return new HttpPostOutboxRoute("result.attempts-confirmed",
            e -> baseUrl + "/internal/v1/submissions/" + e.aggregateId() + "/attempts-confirmed",
            secret, CALLER);
    }

    /** Exam&Grading → Result: Q-04 grader flag (needsReview + note). */
    @Bean
    public OutboxRoute resultGraderFlagRoute(
            @Value("${RESULT_REVIEW_URL:http://result-review-service:8084}") String baseUrl,
            @Value("${app.internal.hmac-secret:replace-with-a-32-byte-minimum-secret}") String secret) {
        return new HttpPostOutboxRoute("result.grader-flag",
            e -> baseUrl + "/internal/v1/submissions/" + e.aggregateId() + "/reviews/grader-flag",
            secret, CALLER);
    }
}
