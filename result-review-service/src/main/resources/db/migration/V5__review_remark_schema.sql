-- R01 / spec 10 §5: schema gaps for Review & remark/finalize flows.
--
-- review: REMARK stores previous_status (T21-T23 return target); T26 assigns
-- regrade_attempt_id when a regrade attempt is confirmed. Spec width for
-- technical_code is varchar(40) (was 64). opened_by is intentionally NOT added:
-- created_by (added in V4) is the single actor column (Q-R2).
ALTER TABLE review
    ADD COLUMN IF NOT EXISTS previous_status varchar(30),
    ADD COLUMN IF NOT EXISTS regrade_attempt_id uuid,
    ALTER COLUMN technical_code TYPE varchar(40);

-- review_note: spec §5 shape is author_id/author_label/text (was
-- grader_id/note). author_label carries the display label (GK1/CL2, D-07).
ALTER TABLE review_note RENAME COLUMN grader_id TO author_id;
ALTER TABLE review_note RENAME COLUMN note TO text;
ALTER TABLE review_note ADD COLUMN IF NOT EXISTS author_label varchar(10);

-- council_decision: decided_by = users.user_id (D-14/E-12); decision_source
-- (COUNCIL|REMARK) only applies to SET_FINAL_SCORE; spec score width is
-- numeric(7,2) and SET_FINAL_SCORE must carry a score.
ALTER TABLE council_decision ALTER COLUMN final_score TYPE numeric(7,2);
ALTER TABLE council_decision ADD COLUMN IF NOT EXISTS decided_by uuid;
ALTER TABLE council_decision ADD COLUMN IF NOT EXISTS decision_source varchar(10);
ALTER TABLE council_decision
    ADD CONSTRAINT chk_council_decision_source
        CHECK (decision_source IS NULL OR decision_source IN ('COUNCIL', 'REMARK')),
    ADD CONSTRAINT chk_council_decision_final_score
        CHECK (decision_type <> 'SET_FINAL_SCORE' OR final_score IS NOT NULL);

-- final_result: superseded_at marks the previous current version during the
-- §9.2 re-finalize transaction; UNIQUE(submission_id,version) guards versioning
-- (submission_id is NULL after purge, so the index is partial per spec).
ALTER TABLE final_result ADD COLUMN IF NOT EXISTS superseded_at timestamptz;
CREATE UNIQUE INDEX IF NOT EXISTS uq_final_result_submission_version
    ON final_result(submission_id, version) WHERE submission_id IS NOT NULL;
