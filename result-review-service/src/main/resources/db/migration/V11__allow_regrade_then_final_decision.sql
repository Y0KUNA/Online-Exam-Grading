-- A review authorized for REGRADE has two legitimate Council decisions:
-- the authorization itself, followed by SET_FINAL_SCORE after the regrade.
-- Keep both as audit history instead of enforcing one decision per review.
ALTER TABLE council_decision
    DROP CONSTRAINT IF EXISTS council_decision_review_id_key;

CREATE INDEX IF NOT EXISTS idx_council_decision_review_id
    ON council_decision(review_id, decided_at);
