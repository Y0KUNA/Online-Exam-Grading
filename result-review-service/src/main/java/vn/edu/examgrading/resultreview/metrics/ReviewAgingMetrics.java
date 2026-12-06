package vn.edu.examgrading.resultreview.metrics;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * §3.2/§9.3 review-aging gauges, evaluated lazily on scrape:
 * <ul>
 *   <li>{@code review_open_age_hours} — age in hours of the oldest unclosed
 *       review (OPEN/ACTION_AUTHORIZED); alerts on reviews stuck awaiting a
 *       council decision or an office action. 0 when none are open.</li>
 *   <li>{@code retention_hold_age_days} — age in days of the oldest
 *       {@code retention_hold} (§9.5 remark window); alerts on remarks left
 *       open past the retention deadline. 0 when no hold is active.</li>
 * </ul>
 */
@Component
public class ReviewAgingMetrics {

    public ReviewAgingMetrics(MeterRegistry meters, JdbcTemplate jdbc) {
        Gauge.builder("review_open_age_hours", jdbc, ReviewAgingMetrics::oldestOpenReviewAgeHours)
            .description("Age in hours of the oldest unclosed review (0 when none)")
            .register(meters);
        Gauge.builder("retention_hold_age_days", jdbc, ReviewAgingMetrics::oldestHoldAgeDays)
            .description("Age in days of the oldest retention hold (0 when none)")
            .register(meters);
    }

    private static double oldestOpenReviewAgeHours(JdbcTemplate jdbc) {
        Double value = jdbc.queryForObject("""
            select coalesce(extract(epoch from (now() - min(opened_at))) / 3600.0, 0)
            from review where status in ('OPEN','ACTION_AUTHORIZED')
            """, Double.class);
        return value == null ? 0 : value;
    }

    private static double oldestHoldAgeDays(JdbcTemplate jdbc) {
        Double value = jdbc.queryForObject("""
            select coalesce(extract(epoch from (now() - min(retention_hold_at))) / 86400.0, 0)
            from final_result where is_current and retention_hold
            """, Double.class);
        return value == null ? 0 : value;
    }
}
