package vn.edu.examgrading.resultreview.job;

import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import vn.edu.examgrading.resultreview.client.PurgeClient;
import vn.edu.examgrading.resultreview.controller.InternalReviewController;

/**
 * §12 safety-net sweep: every 15 minutes re-evaluates §9.1 for submissions
 * stuck in {@code GRADING} untouched for {@code app.reconcile.stale-minutes}
 * (default 15). Covers lost outbox events — re-evaluation is idempotent by
 * nature (unclosed-review guard, unique review index, status replay).
 * Counts state-changing outcomes in {@code reconcile_fixed_total}.
 */
@Component
public class ReconcileGradingJob {

    private static final Logger log = LoggerFactory.getLogger(ReconcileGradingJob.class);

    private final InternalReviewController reviews;
    private final PurgeClient submissions;
    private final MeterRegistry meters;
    private final Duration staleAfter;
    private final int pageSize;

    public ReconcileGradingJob(InternalReviewController reviews, PurgeClient submissions,
            MeterRegistry meters,
            @Value("${app.reconcile.stale-minutes:15}") int staleMinutes,
            @Value("${app.reconcile.page-size:100}") int pageSize) {
        this.reviews = reviews;
        this.submissions = submissions;
        this.meters = meters;
        this.staleAfter = Duration.ofMinutes(staleMinutes);
        this.pageSize = pageSize;
    }

    @Scheduled(cron = "${RECONCILE_GRADING_CRON:0 */15 * * * *}")
    public void run() {
        Instant cutoff = Instant.now().minus(staleAfter);
        String cursor = null;
        int scanned = 0;
        int fixed = 0;
        try {
            do {
                Map<String, Object> page = submissions.listSubmissions("GRADING", cutoff, cursor, pageSize);
                Object itemsObj = page.get("items");
                List<?> items = itemsObj instanceof List<?> l ? l : List.of();
                for (Object itemObj : items) {
                    if (!(itemObj instanceof Map<?, ?> item)) continue;
                    scanned++;
                    UUID submissionId;
                    try {
                        submissionId = UUID.fromString(String.valueOf(item.get("submissionId")));
                    } catch (Exception e) {
                        continue;
                    }
                    try {
                        // null key → always re-evaluates (no stored response);
                        // the evaluation itself is idempotent.
                        Map<String, Object> res = reviews.attemptConfirmed(submissionId, Map.of(), null);
                        String result = String.valueOf(res.get("result"));
                        if ("COMPLETED".equals(result) || "REVIEW_REQUIRED".equals(result) || "T26".equals(result)) {
                            fixed++;
                        }
                    } catch (Exception e) {
                        log.warn("reconcile-grading: evaluation failed for submission {}: {}",
                            submissionId, e.getMessage());
                    }
                }
                Object next = page.get("nextCursor");
                cursor = next instanceof String s && !s.isBlank() ? s : null;
            } while (cursor != null);
        } catch (Exception e) {
            log.error("reconcile-grading sweep failed: {}", e.getMessage(), e);
        }
        if (fixed > 0) {
            meters.counter("reconcile_fixed_total").increment(fixed);
        }
        if (scanned > 0) {
            log.info("reconcile-grading: scanned={} fixed={}", scanned, fixed);
        }
    }
}
