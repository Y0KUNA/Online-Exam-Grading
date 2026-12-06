package vn.edu.examgrading.resultreview.job;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import vn.edu.examgrading.resultreview.client.PurgeClient;
import vn.edu.examgrading.resultreview.controller.InternalReviewController;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Unit tests for {@link ReconcileGradingJob} (§12 reconcile sweep). */
@ExtendWith(MockitoExtension.class)
class ReconcileGradingJobTest {

    @Mock private InternalReviewController reviews;
    @Mock private PurgeClient submissions;

    private SimpleMeterRegistry meters;
    private ReconcileGradingJob job;

    @BeforeEach
    void setUp() {
        meters = new SimpleMeterRegistry();
        job = new ReconcileGradingJob(reviews, submissions, meters, 15, 100);
    }

    @Test
    void run_pagesThroughCandidates_andCountsFixed() {
        UUID s1 = UUID.randomUUID();
        UUID s2 = UUID.randomUUID();
        when(submissions.listSubmissions(eq("GRADING"), any(Instant.class), nullable(String.class), eq(100)))
            .thenReturn(Map.of(
                "items", List.of(Map.of("submissionId", s1.toString())),
                "nextCursor", "cursor-2"))
            .thenReturn(Map.of(
                "items", List.of(Map.of("submissionId", s2.toString())),
                "nextCursor", ""));
        when(reviews.attemptConfirmed(eq(s1), any(), isNull())).thenReturn(Map.of("result", "COMPLETED"));
        when(reviews.attemptConfirmed(eq(s2), any(), isNull())).thenReturn(Map.of("result", "WAITING"));

        job.run();

        verify(submissions, times(2))
            .listSubmissions(eq("GRADING"), any(Instant.class), nullable(String.class), eq(100));
        assertEquals(1.0, meters.counter("reconcile_fixed_total").count());
    }

    @Test
    void run_countsReviewRequiredAndT26AsFixed() {
        UUID s1 = UUID.randomUUID();
        UUID s2 = UUID.randomUUID();
        UUID s3 = UUID.randomUUID();
        when(submissions.listSubmissions(eq("GRADING"), any(Instant.class), nullable(String.class), eq(100)))
            .thenReturn(Map.of("items", List.of(
                Map.of("submissionId", s1.toString()),
                Map.of("submissionId", s2.toString()),
                Map.of("submissionId", s3.toString())), "nextCursor", ""));
        when(reviews.attemptConfirmed(eq(s1), any(), isNull())).thenReturn(Map.of("result", "REVIEW_REQUIRED"));
        when(reviews.attemptConfirmed(eq(s2), any(), isNull())).thenReturn(Map.of("result", "T26"));
        when(reviews.attemptConfirmed(eq(s3), any(), isNull())).thenReturn(Map.of("result", "SKIPPED_OPEN_REVIEW"));

        job.run();

        assertEquals(2.0, meters.counter("reconcile_fixed_total").count());
    }

    @Test
    void run_continuesOnItemFailure() {
        UUID s1 = UUID.randomUUID();
        UUID s2 = UUID.randomUUID();
        when(submissions.listSubmissions(eq("GRADING"), any(Instant.class), nullable(String.class), eq(100)))
            .thenReturn(Map.of("items", List.of(
                Map.of("submissionId", s1.toString()),
                Map.of("submissionId", s2.toString())), "nextCursor", ""));
        when(reviews.attemptConfirmed(eq(s1), any(), isNull()))
            .thenThrow(new RuntimeException("snapshot down"));
        when(reviews.attemptConfirmed(eq(s2), any(), isNull())).thenReturn(Map.of("result", "COMPLETED"));

        job.run();

        verify(reviews).attemptConfirmed(eq(s2), any(), isNull());
        assertEquals(1.0, meters.counter("reconcile_fixed_total").count());
    }

    @Test
    void run_feedFailure_doesNotThrow() {
        when(submissions.listSubmissions(eq("GRADING"), any(Instant.class), nullable(String.class), eq(100)))
            .thenThrow(new RuntimeException("submission down"));

        assertDoesNotThrow(() -> job.run());
        assertEquals(0.0, meters.counter("reconcile_fixed_total").count());
    }

    @Test
    void run_noCandidates_noMetric() {
        when(submissions.listSubmissions(eq("GRADING"), any(Instant.class), nullable(String.class), eq(100)))
            .thenReturn(Map.of("items", List.of(), "nextCursor", ""));

        job.run();

        assertEquals(0.0, meters.counter("reconcile_fixed_total").count());
        verifyNoInteractions(reviews);
    }
}
