package vn.edu.examgrading.resultreview.repository;

import org.springframework.jdbc.core.JdbcTemplate;

/** @deprecated Use {@link FinalResultRepository}; kept for source compatibility. */
@Deprecated(forRemoval = true)
public class JdbcFinalResultRepository extends FinalResultRepository {
    public JdbcFinalResultRepository(JdbcTemplate jdbc) { super(jdbc); }
}
