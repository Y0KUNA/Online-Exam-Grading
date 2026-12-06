package vn.edu.examgrading.resultreview.metrics;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

@ExtendWith(MockitoExtension.class)
@SuppressWarnings("null")
class ReviewAgingMetricsTest {

    @Mock private JdbcTemplate jdbc;

    @Test
    void gauges_reportOldestOpenReviewAndHoldAge() {
        SimpleMeterRegistry meters = new SimpleMeterRegistry();
        when(jdbc.queryForObject(contains("min(opened_at)"), eq(Double.class))).thenReturn(36.5);
        when(jdbc.queryForObject(contains("retention_hold_at"), eq(Double.class))).thenReturn(10.0);

        new ReviewAgingMetrics(meters, jdbc);

        assertEquals(36.5, meters.get("review_open_age_hours").gauge().value());
        assertEquals(10.0, meters.get("retention_hold_age_days").gauge().value());
    }

    @Test
    void gauges_defaultToZero() {
        SimpleMeterRegistry meters = new SimpleMeterRegistry();
        when(jdbc.queryForObject(anyString(), eq(Double.class))).thenReturn(null);

        new ReviewAgingMetrics(meters, jdbc);

        assertEquals(0.0, meters.get("review_open_age_hours").gauge().value());
        assertEquals(0.0, meters.get("retention_hold_age_days").gauge().value());
    }
}
