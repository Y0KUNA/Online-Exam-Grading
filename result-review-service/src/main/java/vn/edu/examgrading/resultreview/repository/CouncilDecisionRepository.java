package vn.edu.examgrading.resultreview.repository;

import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Persistence boundary for council decisions. */
@Repository
public class CouncilDecisionRepository {
    private final JdbcTemplate jdbc;

    public CouncilDecisionRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public void insert(UUID decisionId, UUID reviewId, String type, BigDecimal finalScore,
            String reason, UUID decidedBy, String source) {
        jdbc.update("insert into council_decision(decision_id,review_id,decision_type,final_score,reason,decided_by,decision_source) values (?,?,?,?,?,?,?)",
            decisionId, reviewId, type, finalScore, reason, decidedBy, source);
    }
}
